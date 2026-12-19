package com.nhom5.toeicbackend;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nhom5.toeicbackend.service.DangNhapServiceImpl;
import com.nhom5.toeicbackend.service.PasswordResetDeliveryService;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử tích hợp WP-4B: Tích hợp gửi email đặt lại mật khẩu qua SMTP (JavaMailSender).
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp4bSmtpIntegrationTest {

    private static final Pattern RESET_URL_PATTERN =
            Pattern.compile("https?://[^\\s\"<>]+/reset-password\\?token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DangNhapServiceImpl dangNhapServiceImpl;

    @Autowired
    private PasswordResetDeliveryService deliveryService;

    @Autowired
    private Environment springEnvironment;

    private String registerTempStudent(String prefix, String password, String fullName) throws Exception {
        String email = prefix + "_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"fullName\":\"" + fullName + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        return email;
    }

    private void cleanupUser(String email) {
        jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
        jdbcTemplate.update("DELETE FROM users WHERE email = ?", email);
    }

    private void resetDeliveryDefaults() {
        deliveryService.setMailEnabled(false);
        deliveryService.setJavaMailSender(null);
        deliveryService.setAppEnv("dev");
        deliveryService.setEnvironment(springEnvironment);
        deliveryService.setMailFrom("");
        deliveryService.setMailHost("");
        deliveryService.setMailPort(587);
        deliveryService.setMailUsername("");
        deliveryService.setMailPassword("");
        deliveryService.setSmtpAuth(true);
        dangNhapServiceImpl.setAppEnv("dev");
        dangNhapServiceImpl.setStrictEmailCheck(false);
        dangNhapServiceImpl.setDevExposeResetLink(false);
        dangNhapServiceImpl.setEnvironment(springEnvironment);
        dangNhapServiceImpl.setClock(Clock.systemUTC());
        dangNhapServiceImpl.clearResetRateLimitWindows();
    }

    private static JavaMailSenderImpl createConfiguredSender(String host, int port, String username, String password, boolean auth) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        if (username != null) sender.setUsername(username);
        if (password != null) sender.setPassword(password);
        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", String.valueOf(auth));
        props.put("mail.smtp.starttls.enable", "false");
        props.put("mail.smtp.connectiontimeout", "1500");
        props.put("mail.smtp.timeout", "1500");
        return sender;
    }

    private static String extractBodyText(MimeMessage message) throws Exception {
        message.saveChanges();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        message.writeTo(baos);
        MimeMessage parsed = new MimeMessage((jakarta.mail.Session) null, new ByteArrayInputStream(baos.toByteArray()));
        return extractPartText(parsed);
    }

    private static String extractPartText(Part part) throws Exception {
        Object content = part.getContent();
        if (content instanceof Multipart mp) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) {
                sb.append(extractPartText(mp.getBodyPart(i))).append("\n");
            }
            return sb.toString();
        }
        return content != null ? String.valueOf(content) : "";
    }

    // 1. JavaMailSender được Spring Boot cấu hình đúng từ properties / env variables
    @Test
    @DisplayName("WP4B-01: Spring Boot tự cấu hình JavaMailSenderImpl đúng từ spring.mail.* và app.mail.*")
    void testJavaMailSenderAutoConfigurationFromProperties() {
        new ApplicationContextRunner()
                .withUserConfiguration(MailSenderAutoConfiguration.class)
                .withPropertyValues(
                        "spring.mail.host=smtp.example.org",
                        "spring.mail.port=587",
                        "spring.mail.username=noreply@gotoeic.vn",
                        "spring.mail.password=dummy-test-secret",
                        "spring.mail.default-encoding=UTF-8",
                        "spring.mail.properties.mail.smtp.auth=true",
                        "spring.mail.properties.mail.smtp.starttls.enable=true"
                )
                .run(ctx -> {
                    assertTrue(ctx.containsBean("mailSender"), "Phải khởi tạo bean JavaMailSender");
                    JavaMailSender bean = ctx.getBean(JavaMailSender.class);
                    assertInstanceOf(JavaMailSenderImpl.class, bean);
                    JavaMailSenderImpl impl = (JavaMailSenderImpl) bean;
                    assertEquals("smtp.example.org", impl.getHost());
                    assertEquals(587, impl.getPort());
                    assertEquals("noreply@gotoeic.vn", impl.getUsername());
                    assertEquals("dummy-test-secret", impl.getPassword());
                    assertEquals("UTF-8", impl.getDefaultEncoding());
                    assertEquals("true", impl.getJavaMailProperties().getProperty("mail.smtp.auth"));
                    assertEquals("true", impl.getJavaMailProperties().getProperty("mail.smtp.starttls.enable"));
                });
    }

    // 2, 3, 7, 9, 10, 11. Mock SMTP gửi email thành công, đúng reset link HTML+text, không lộ token ở log/API, dùng 1 lần, rate limit & CSRF
    @Test
    @DisplayName("WP4B-02/03/07/09/10/11: Gửi email qua mock JavaMailSender, đúng HTML/Text reset link, dùng 1 lần, không lộ token log/API, CSRF & rate-limit")
    void testMockSmtpSendResetEmailLinkSecuritySingleUseAndCsrf() throws Exception {
        String email = registerTempStudent("wp4b_ok", "InitPass123", "Nguyen Van Minh");
        assertFalse(PasswordResetDeliveryService.buildHtmlBody("Nguyen <script>alert(1)</script>", "https://gotoeic.vn/reset-password?token=t1")
                .contains("<script>"), "Template HTML email phải escape ký tự nguy hiểm");
        Logger deliveryLogger = (Logger) LoggerFactory.getLogger(PasswordResetDeliveryService.class);
        Logger serviceLogger = (Logger) LoggerFactory.getLogger(DangNhapServiceImpl.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        deliveryLogger.addAppender(appender);
        serviceLogger.addAppender(appender);

        try {
            JavaMailSender mockSender = mock(JavaMailSender.class);
            JavaMailSenderImpl messageFactory = new JavaMailSenderImpl();
            when(mockSender.createMimeMessage()).thenAnswer(inv -> messageFactory.createMimeMessage());

            deliveryService.setJavaMailSender(mockSender);
            deliveryService.setMailFrom("noreply@gotoeic.test");
            deliveryService.setMailHost("smtp.gotoeic.test");
            deliveryService.setMailPort(587);
            deliveryService.setMailUsername("noreply@gotoeic.test");
            deliveryService.setMailPassword("mock-pass-value");
            deliveryService.setSmtpAuth(true);
            deliveryService.setMailEnabled(true);

            // Bật devExposeResetLink=true nhưng mailEnabled=true -> KHÔNG BAO GIỜ trả demoResetUrl trong response
            dangNhapServiceImpl.setDevExposeResetLink(true);
            dangNhapServiceImpl.clearResetRateLimitWindows();

            // Kiểm tra CSRF vẫn bảo vệ forgot-password & reset-password ngay cả khi bật SMTP
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            mockMvc.perform(post("/api/auth/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"abc\",\"newPassword\":\"MatKhauMoi9\",\"confirmPassword\":\"MatKhauMoi9\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            verify(mockSender, never()).send(any(MimeMessage.class));

            // Gửi yêu cầu hợp lệ với X-CSRF-TOKEN
            String responseJson = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .header("Host", "gotoeic.local")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();

            ArgumentCaptor<MimeMessage> mailCaptor = ArgumentCaptor.forClass(MimeMessage.class);
            verify(mockSender, times(1)).send(mailCaptor.capture());

            MimeMessage sentMail = mailCaptor.getValue();
            assertEquals("[GoToeic] Đặt lại mật khẩu tài khoản của bạn", sentMail.getSubject());
            assertEquals("noreply@gotoeic.test", ((InternetAddress) sentMail.getFrom()[0]).getAddress());
            assertEquals(email, ((InternetAddress) sentMail.getAllRecipients()[0]).getAddress());

            String fullEmailContent = extractBodyText(sentMail);
            assertTrue(fullEmailContent.contains("<html"), "Email phải có phần HTML responsive");
            assertTrue(fullEmailContent.contains("Nguyen Van Minh"), "Email phải chào đúng tên người dùng");

            Matcher matcher = RESET_URL_PATTERN.matcher(fullEmailContent);
            assertTrue(matcher.find(), "Email phải chứa liên kết /reset-password?token=...");
            String rawToken = matcher.group(1);

            // Không lộ token, URL hoặc email đầy đủ trong log hay JSON response
            assertFalse(responseJson.contains(rawToken));
            for (ILoggingEvent ev : appender.list) {
                String msg = ev.getFormattedMessage();
                assertFalse(msg.contains("token="), "Log không được chứa URL token");
                assertFalse(msg.contains(rawToken), "Log không được chứa raw token");
                assertFalse(msg.contains(email), "Log không được ghi nguyên văn email tài khoản");
                assertFalse(msg.contains("mock-pass-value"), "Log không được chứa SMTP password");
            }

            // Mở link trên website -> validate -> đặt lại mật khẩu -> dùng lại lần 2 bị chặn
            mockMvc.perform(get("/api/auth/reset-password/validate").param("token", rawToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(true));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/reset-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"SmtpNewPass9\",\"confirmPassword\":\"SmtpNewPass9\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/reset-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"AnotherPass9\",\"confirmPassword\":\"AnotherPass9\"}"))
                    .andExpect(status().isBadRequest());

            CsrfTestSupport.loginWithCsrf(mockMvc, email, "SmtpNewPass9");

            // Kiểm tra rate-limit 5 yêu cầu / 15 phút vẫn hoạt động khi bật SMTP (đã gửi 1 lần ở trên -> còn 4 lần OK, lần 6 bị 429)
            for (int i = 0; i < 4; i++) {
                mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + email + "\"}"))
                        .andExpect(status().isOk());
            }
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.rateLimited").value(true));
        } finally {
            deliveryLogger.detachAppender(appender);
            serviceLogger.detachAppender(appender);
            appender.stop();
            resetDeliveryDefaults();
            cleanupUser(email);
        }
    }

    // Kiểm thử JavaMailSenderImpl (bean thực tế) qua spy + chống dò tìm tài khoản tuyệt đối
    @Test
    @DisplayName("WP4B-02B: JavaMailSenderImpl xác thực transport & gửi MimeMessage thành công với phản hồi production chống dò email")
    void testJavaMailSenderImplTransportAndAntiUserEnumeration() throws Exception {
        String email = registerTempStudent("wp4b_impl", "ImplPass123", "Hoc Vien SMTP");
        AtomicReference<MimeMessage> capturedMime = new AtomicReference<>();

        try {
            JavaMailSenderImpl spySender = spy(createConfiguredSender(
                    "smtp.gotoeic.test", 587, "noreply@gotoeic.test", "secret-pass", true));
            doNothing().when(spySender).testConnection();
            doAnswer(invocation -> {
                capturedMime.set(invocation.getArgument(0));
                return null;
            }).when(spySender).send(any(MimeMessage.class));

            deliveryService.setJavaMailSender(spySender);
            deliveryService.setMailFrom("noreply@gotoeic.test");
            deliveryService.setMailHost("smtp.gotoeic.test");
            deliveryService.setMailPort(587);
            deliveryService.setMailUsername("noreply@gotoeic.test");
            deliveryService.setMailPassword("secret-pass");
            deliveryService.setSmtpAuth(true);
            deliveryService.setMailEnabled(true);

            // Chạy trên cấu hình production: sai/đúng/khóa email đều cho response đồng nhất 100%
            dangNhapServiceImpl.setAppEnv("prod");
            dangNhapServiceImpl.setStrictEmailCheck(true);
            dangNhapServiceImpl.setDevExposeResetLink(true);

            String activeJson = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();

            String lockedJson = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"locked@gmail.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();

            String unknownJson = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"unknown_enum_probe@gmail.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();

            assertEquals(unknownJson, activeJson);
            assertEquals(unknownJson, lockedJson);
            verify(spySender, times(3)).testConnection();
            verify(spySender, times(1)).send(any(MimeMessage.class));
            assertNotNull(capturedMime.get());
            String body = extractBodyText(capturedMime.get());
            assertTrue(body.contains("/reset-password?token="), "MimeMessage phải chứa reset link");
        } finally {
            resetDeliveryDefaults();
            cleanupUser(email);
        }
    }

    // 4 & 5 & 8. SMTP credentials sai & SMTP server không kết nối được -> 503 đồng nhất, thu hồi token & không lộ lỗi/mật khẩu
    @Test
    @DisplayName("WP4B-04/05/08: Sai SMTP credentials hoặc mất kết nối SMTP server đều trả 503 đồng nhất (kể cả email không tồn tại) & không lưu token rác")
    void testSmtpWrongCredentialsAndUnreachableServerFailUniformlyWithoutEnumeration() throws Exception {
        String email = registerTempStudent("wp4b_fail", "FailPass123", "SMTP Fail User");
        Logger deliveryLogger = (Logger) LoggerFactory.getLogger(PasswordResetDeliveryService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        deliveryLogger.addAppender(appender);

        try {
            // Case 4: SMTP từ chối xác thực (AuthenticationFailedException / 535) trước khi tra cứu user
            JavaMailSenderImpl spyAuthFail = spy(createConfiguredSender(
                    "smtp.gotoeic.test", 587, "wrong_user@gmail.com", "SUPER_SECRET_WRONG_PASS", true));
            doThrow(new AuthenticationFailedException("535 5.7.8 Authentication credentials invalid"))
                    .when(spyAuthFail).testConnection();

            deliveryService.setJavaMailSender(spyAuthFail);
            deliveryService.setMailFrom("noreply@gotoeic.test");
            deliveryService.setMailHost("smtp.gotoeic.test");
            deliveryService.setMailPort(587);
            deliveryService.setMailUsername("wrong_user@gmail.com");
            deliveryService.setMailPassword("SUPER_SECRET_WRONG_PASS");
            deliveryService.setSmtpAuth(true);
            deliveryService.setMailEnabled(true);

            String activeErr = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.serviceUnavailable").value(true))
                    .andReturn().getResponse().getContentAsString();

            String lockedErr = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"locked@gmail.com\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andReturn().getResponse().getContentAsString();

            String unknownErr = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"unknown_auth_probe@gmail.com\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andReturn().getResponse().getContentAsString();

            assertEquals(unknownErr, activeErr);
            assertEquals(unknownErr, lockedErr);
            verify(spyAuthFail, never()).send(any(MimeMessage.class));
            assertNull(jdbcTemplate.queryForObject(
                    "SELECT reset_token FROM users WHERE email = ?", String.class, email));

            // Case 5: SMTP server không kết nối được (ConnectException / MessagingException)
            JavaMailSenderImpl spyConnFail = spy(createConfiguredSender(
                    "smtp.unreachable.local", 587, "user@gmail.com", "SECRET_SMTP_PASS", true));
            doThrow(new MessagingException("Could not connect to SMTP host", new ConnectException("Connection refused")))
                    .when(spyConnFail).testConnection();

            deliveryService.setJavaMailSender(spyConnFail);
            deliveryService.setMailHost("smtp.unreachable.local");
            deliveryService.setMailUsername("user@gmail.com");
            deliveryService.setMailPassword("SECRET_SMTP_PASS");

            String connActive = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andReturn().getResponse().getContentAsString();

            String connUnknown = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"unknown_conn_probe@gmail.com\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andReturn().getResponse().getContentAsString();

            assertEquals(connUnknown, connActive);
            verify(spyConnFail, never()).send(any(MimeMessage.class));

            // Case phụ: Mock JavaMailSender ném lỗi trực tiếp trong send() -> thu hồi token và trả 503
            JavaMailSender throwingMock = mock(JavaMailSender.class);
            when(throwingMock.createMimeMessage()).thenReturn(new JavaMailSenderImpl().createMimeMessage());
            doThrow(new MailSendException("Simulated send failure for " + email))
                    .doThrow(new MailAuthenticationException("Bad auth"))
                    .when(throwingMock).send(any(MimeMessage.class));
            deliveryService.setJavaMailSender(throwingMock);

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.success").value(false));
            assertNull(jdbcTemplate.queryForObject(
                    "SELECT reset_token FROM users WHERE email = ?", String.class, email));

            // Đảm bảo log lỗi tuyệt đối không lộ email tài khoản hay SMTP password
            for (ILoggingEvent ev : appender.list) {
                String msg = ev.getFormattedMessage();
                assertFalse(msg.contains("SUPER_SECRET_WRONG_PASS"));
                assertFalse(msg.contains("SECRET_SMTP_PASS"));
                assertFalse(msg.contains(email));
            }
        } finally {
            deliveryLogger.detachAppender(appender);
            appender.stop();
            resetDeliveryDefaults();
            cleanupUser(email);
        }
    }

    // 6. Thiếu cấu hình SMTP trong production phải bị phát hiện khi khởi động (fail-fast)
    @Test
    @DisplayName("WP4B-06: Production bật APP_MAIL_ENABLED=true nhưng thiếu cấu hình SMTP -> fail-fast khi khởi động & chặn gửi giả")
    void testMissingSmtpConfigInProductionFailsFastOnStartup() {
        // Trường hợp thiếu JavaMailSender hoặc thiếu host/password khi production bật email
        PasswordResetDeliveryService missingHost = new PasswordResetDeliveryService(true);
        missingHost.setAppEnv("prod");
        missingHost.setMailHost("");
        missingHost.setMailFrom("noreply@gotoeic.vn");
        missingHost.setJavaMailSender(new JavaMailSenderImpl());
        assertThrows(IllegalStateException.class, missingHost::validateProductionConfiguration);

        // Trường hợp có host nhưng thiếu password khi mail.smtp.auth=true
        JavaMailSenderImpl missingPasswordSender = createConfiguredSender("smtp.gmail.com", 587, "noreply@gmail.com", "", true);
        PasswordResetDeliveryService missingPassword = new PasswordResetDeliveryService(true);
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("production");
        missingPassword.setEnvironment(prodEnv);
        missingPassword.setMailHost("smtp.gmail.com");
        missingPassword.setMailFrom("noreply@gmail.com");
        missingPassword.setMailUsername("noreply@gmail.com");
        missingPassword.setMailPassword("");
        missingPassword.setSmtpAuth(true);
        missingPassword.setJavaMailSender(missingPasswordSender);
        assertFalse(missingPassword.isSmtpConfigured());
        assertThrows(IllegalStateException.class, missingPassword::validateProductionConfiguration);

        // Trường hợp đủ cấu hình hợp lệ trong production -> khởi động bình thường
        JavaMailSenderImpl validProdSender = createConfiguredSender("smtp.gmail.com", 587, "noreply@gmail.com", "app-password-placeholder", true);
        PasswordResetDeliveryService validProd = new PasswordResetDeliveryService(true);
        validProd.setEnvironment(prodEnv);
        validProd.setMailFrom("noreply@gmail.com");
        validProd.setJavaMailSender(validProdSender);
        assertTrue(validProd.isSmtpConfigured());
        assertDoesNotThrow(validProd::validateProductionConfiguration);

        // Kiểm chứng thêm trong Spring ApplicationContext thật: production bật APP_MAIL_ENABLED=true nhưng host trống -> fail khởi động
        new ApplicationContextRunner()
                .withUserConfiguration(MailSenderAutoConfiguration.class, PasswordResetDeliveryService.class)
                .withPropertyValues(
                        "app.env=prod",
                        "app.mail.enabled=true",
                        "spring.mail.host=",
                        "spring.mail.username=",
                        "spring.mail.password="
                )
                .run(ctx -> {
                    assertNotNull(ctx.getStartupFailure(),
                            "Context production bật email nhưng thiếu SMTP config phải thất bại khi khởi động");
                });
    }
}
