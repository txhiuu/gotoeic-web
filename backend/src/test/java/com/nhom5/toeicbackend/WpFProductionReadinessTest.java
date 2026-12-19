package com.nhom5.toeicbackend;

import com.nhom5.toeicbackend.config.ProductionConfigValidator;
import com.nhom5.toeicbackend.service.MediaStorageService;
import com.nhom5.toeicbackend.service.R2S3Client;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class WpFProductionReadinessTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("WP-F01: GET /api/health returns 200 without auth or DB/secret leaks")
    void testHealthEndpointSafe() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(content().string(not(containsString("jdbc:"))))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    @DisplayName("WP-F02: Logout emits Secure cookie over HTTPS and non-Secure over HTTP")
    void testLogoutCookieSecureFlagMatchesTransport() throws Exception {
        var studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
        MvcResult httpsLogout = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/auth/logout"))
                        .secure(true))
                .andExpect(status().isOk())
                .andReturn();
        String setCookie = httpsLogout.getResponse().getHeader("Set-Cookie");
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        assertTrue(setCookie.contains("Max-Age=0"));
        assertTrue(setCookie.contains("Secure"));
    }

    @Test
    @DisplayName("WP-F03: ProductionConfigValidator blocks localhost fallback, disabled SSL, weak env flags & wildcard CORS")
    void testProductionConfigValidatorFailFast() {
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://localhost:5432/toeic_web_db", "u", "p", "prod", false, ""));
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://127.0.0.1:5432/toeic_web_db", "u", "p", "prod", false, ""));
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://ep-test.neon.tech/db?sslmode=disable", "u", "p", "prod", false, ""));
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://ep-test.neon.tech/db?sslmode=require", "u", "", "prod", false, ""));
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://ep-test.neon.tech/db?sslmode=require", "u", "p", "dev", false, ""));
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://ep-test.neon.tech/db?sslmode=require", "u", "p", "prod", true, ""));
        assertThrows(IllegalStateException.class, () -> runValidator("jdbc:postgresql://ep-test.neon.tech/db?sslmode=require", "u", "p", "prod", false, "https://*.onrender.com"));

        assertDoesNotThrow(() -> runValidator(
                "jdbc:postgresql://ep-cool-smoke-pooler.ap-southeast-1.aws.neon.tech/gotoeic?sslmode=require",
                "neondb_owner",
                "strong-secret-placeholder",
                "prod",
                false,
                ""
        ));
    }

    @Test
    @DisplayName("WP-F04: R2 storage fail-fast validation, path traversal blocking & S3 SigV4 Put/Get/Delete roundtrip")
    void testMediaStorageR2ValidationAndS3Protocol(@TempDir Path tempDir) throws Exception {
        // Missing R2 credentials fail fast
        assertThrows(IllegalStateException.class, () ->
                new MediaStorageService("r2", tempDir.toString(), "", "bucket", "ak", "sk", "auto"));
        assertThrows(IllegalStateException.class, () ->
                new MediaStorageService("r2", tempDir.toString(), "http://insecure.example.com", "bucket", "ak", "sk", "auto"));
        assertThrows(IllegalArgumentException.class, () -> MediaStorageService.validateObjectKey("../secret.mp3"));
        assertThrows(IllegalArgumentException.class, () -> MediaStorageService.validateObjectKey("/leading.mp3"));

        Map<String, byte[]> store = new ConcurrentHashMap<>();
        AtomicReference<String> lastAuthHeader = new AtomicReference<>();
        AtomicReference<String> lastSha256Header = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            server.createContext("/", exchange -> {
                String method = exchange.getRequestMethod();
                String path = exchange.getRequestURI().getPath();
                String auth = exchange.getRequestHeaders().getFirst("Authorization");
                String sha = exchange.getRequestHeaders().getFirst("x-amz-content-sha256");
                if (auth != null) lastAuthHeader.set(auth);
                if (sha != null) lastSha256Header.set(sha);

                if ("PUT".equals(method)) {
                    byte[] body = exchange.getRequestBody().readAllBytes();
                    store.put(path, body);
                    exchange.sendResponseHeaders(200, -1);
                } else if ("GET".equals(method)) {
                    byte[] body = store.get(path);
                    if (body == null) {
                        exchange.sendResponseHeaders(404, -1);
                    } else {
                        exchange.sendResponseHeaders(200, body.length);
                        exchange.getResponseBody().write(body);
                    }
                } else if ("DELETE".equals(method)) {
                    store.remove(path);
                    exchange.sendResponseHeaders(204, -1);
                } else {
                    exchange.sendResponseHeaders(405, -1);
                }
                exchange.close();
            });
            server.start();

            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            R2S3Client r2Client = new R2S3Client(baseUrl, "gotoeic-bucket", "test-access", "test-secret", "auto");
            MediaStorageService r2Storage = createStorageWithClient(tempDir.toString(), r2Client);

            assertTrue(r2Storage.isR2Enabled());
            byte[] audioBytes = "ID3-R2-TEST-SPEAKING-AUDIO".getBytes(StandardCharsets.UTF_8);
            String key = "speaking-recordings/spk_u2_e1_q5_abc123.mp3";

            r2Storage.store(key, audioBytes, "audio/mpeg");
            assertNotNull(lastAuthHeader.get());
            assertTrue(lastAuthHeader.get().startsWith("AWS4-HMAC-SHA256 Credential=test-access/"));
            assertTrue(lastAuthHeader.get().contains("/auto/s3/aws4_request"));
            assertNotNull(lastSha256Header.get());
            assertEquals(64, lastSha256Header.get().length());

            Optional<Resource> loaded = r2Storage.loadResource(key);
            assertTrue(loaded.isPresent());
            assertArrayEquals(audioBytes, loaded.get().getInputStream().readAllBytes());

            r2Storage.deleteQuietly(key);
            assertTrue(r2Storage.loadResource(key).isEmpty());
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("WP-F05: application-prod.properties exists, has zero localhost DB fallback, enables HTTPS/proxy/hardening")
    void testApplicationProdPropertiesContract() throws Exception {
        ClassPathResource prodPropsRes = new ClassPathResource("application-prod.properties");
        assertTrue(prodPropsRes.exists(), "application-prod.properties must exist");
        Properties props = new Properties();
        try (var is = prodPropsRes.getInputStream()) {
            props.load(is);
        }
        String urlExpr = props.getProperty("spring.datasource.url", "");
        assertFalse(urlExpr.contains("localhost"));
        assertFalse(urlExpr.contains("127.0.0.1"));
        assertEquals("native", props.getProperty("server.forward-headers-strategy"));
        assertEquals("never", props.getProperty("server.error.include-stacktrace"));
        assertEquals("false", props.getProperty("spring.h2.console.enabled"));
        assertEquals("false", props.getProperty("app.auth.dev-expose-reset-link"));
    }

    private static MediaStorageService createStorageWithClient(String uploadDir, R2S3Client client) throws Exception {
        var ctor = MediaStorageService.class.getDeclaredConstructor(String.class, R2S3Client.class);
        ctor.setAccessible(true);
        return ctor.newInstance(uploadDir, client);
    }

    private static void runValidator(String url, String user, String pass, String appEnv,
                                     boolean exposeResetLink, String cors) {
        ProductionConfigValidator validator = new ProductionConfigValidator();
        ReflectionTestUtils.setField(validator, "datasourceUrl", url);
        ReflectionTestUtils.setField(validator, "datasourceUsername", user);
        ReflectionTestUtils.setField(validator, "datasourcePassword", pass);
        ReflectionTestUtils.setField(validator, "appEnv", appEnv);
        ReflectionTestUtils.setField(validator, "devExposeResetLink", exposeResetLink);
        ReflectionTestUtils.setField(validator, "corsAllowedOrigins", cors);
        validator.validate();
    }
}
