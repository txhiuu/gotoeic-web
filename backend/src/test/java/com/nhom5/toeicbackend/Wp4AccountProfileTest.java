package com.nhom5.toeicbackend;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.service.DangNhapServiceImpl;
import com.nhom5.toeicbackend.service.PasswordResetDeliveryService;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tích hợp WP-4 (Đăng ký >= 8 ký tự, Hồ sơ cá nhân, Đổi mật khẩu, Quên & Đặt lại mật khẩu token 15 phút).
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp4AccountProfileTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserDAO userDAO;

    @Autowired
    private DangNhapServiceImpl dangNhapServiceImpl;

    @Autowired
    private PasswordResetDeliveryService passwordResetDeliveryService;

    @Autowired
    private Environment springEnvironment;

    private String registerTempUser(String prefix, String password) throws Exception {
        String email = prefix + "_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"fullName\":\"Nguyen Van Test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        return email;
    }

    private MockHttpSession loginAs(String email, String password) throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, email, password);
    }

    private void cleanupUser(String email) {
        jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
        jdbcTemplate.update("DELETE FROM users WHERE email = ?", email);
    }

    private static String sha256Hex(String rawToken) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(md.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("WP4-01: Đăng ký bắt buộc >= 8 ký tự, email trùng bị từ chối và lưu BCrypt")
    void testRegisterPasswordLengthAndDuplicateValidation() throws Exception {
        String shortEmail = "wp4_short_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + shortEmail + "\",\"password\":\"1234567\",\"fullName\":\"Test User\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("8 ký tự")));

        String validEmail = registerTempUser("wp4_reg", "MatKhau8KyTu");
        try {
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + validEmail.toUpperCase() + "\",\"password\":\"MatKhau8KyTu\",\"fullName\":\"Other User\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value(containsString("Email đã được sử dụng")));

            String storedHash = jdbcTemplate.queryForObject(
                    "SELECT password FROM users WHERE email = ?", String.class, validEmail);
            assertNotNull(storedHash);
            assertTrue(storedHash.startsWith("$2"));
        } finally {
            cleanupUser(validEmail);
        }
    }

    @Test
    @DisplayName("WP4-02: GET/PUT /api/auth/profile bảo vệ session, khóa sửa email/role và hủy session nếu tài khoản bị khóa")
    void testProfileViewUpdateAndInactiveSessionInvalidation() throws Exception {
        mockMvc.perform(get("/api/auth/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, put("/api/auth/profile"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Hacker\"}"))
                .andExpect(status().isUnauthorized());

        String email = registerTempUser("wp4_prof", "ProfilePass123");
        try {
            MockHttpSession session = loginAs(email, "ProfilePass123");

            mockMvc.perform(get("/api/auth/profile").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.user.email").value(email))
                    .andExpect(jsonPath("$.user.fullName").value("Nguyen Van Test"))
                    .andExpect(jsonPath("$.user.role").value("STUDENT"))
                    .andExpect(jsonPath("$.user.createdAt").exists())
                    .andExpect(jsonPath("$.user.password").doesNotExist());

            // Tên trống bị từ chối 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, put("/api/auth/profile"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"   \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            // Thử gửi kèm email & role trong payload nhưng hệ thống phải bỏ qua và chỉ cập nhật fullName
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, put("/api/auth/profile"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Tran Minh Anh\",\"email\":\"hijack@gmail.com\",\"role\":\"ADMIN\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.user.fullName").value("Tran Minh Anh"))
                    .andExpect(jsonPath("$.user.email").value(email))
                    .andExpect(jsonPath("$.user.role").value("STUDENT"));

            // Mô phỏng F5 qua /api/auth/me vẫn trả tên mới và createdAt
            mockMvc.perform(get("/api/auth/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fullName").value("Tran Minh Anh"))
                    .andExpect(jsonPath("$.email").value(email))
                    .andExpect(jsonPath("$.createdAt").exists());

            // Khóa tài khoản trên DB -> mọi truy cập profile tiếp theo phải bị từ chối 401
            jdbcTemplate.update("UPDATE users SET is_active = FALSE WHERE email = ?", email);
            mockMvc.perform(get("/api/auth/profile").session(session))
                    .andExpect(status().isUnauthorized());
        } finally {
            cleanupUser(email);
        }
    }

    @Test
    @DisplayName("WP4-03: POST /api/auth/change-password kiểm tra MK cũ, >= 8 ký tự, cấm trùng MK cũ và xoay sessionId")
    void testChangePasswordRulesAndSessionRotation() throws Exception {
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/change-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"OldPass123\",\"newPassword\":\"NewPass123\",\"confirmPassword\":\"NewPass123\"}"))
                .andExpect(status().isUnauthorized());

        String email = registerTempUser("wp4_chgpw", "OldPass123");
        try {
            MockHttpSession session = loginAs(email, "OldPass123");
            String oldSessionId = session.getId();

            // Sai mật khẩu hiện tại
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/auth/change-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"WrongOld123\",\"newPassword\":\"NewPass123\",\"confirmPassword\":\"NewPass123\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            // Mật khẩu mới < 8 ký tự
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/auth/change-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"OldPass123\",\"newPassword\":\"Short7\",\"confirmPassword\":\"Short7\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            // Mật khẩu mới trùng mật khẩu cũ
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/auth/change-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"OldPass123\",\"newPassword\":\"OldPass123\",\"confirmPassword\":\"OldPass123\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            // Xác nhận mật khẩu không khớp
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/auth/change-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"OldPass123\",\"newPassword\":\"NewPass123\",\"confirmPassword\":\"Mismatch1\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            // Đổi thành công -> đổi sessionId
            MvcResult okRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/auth/change-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"OldPass123\",\"newPassword\":\"BrandNew99\",\"confirmPassword\":\"BrandNew99\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andReturn();
            assertNotEquals(oldSessionId, okRes.getRequest().getSession(false).getId());

            // Mật khẩu cũ không còn đăng nhập được, mật khẩu mới đăng nhập được
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"OldPass123\"}"))
                    .andExpect(status().isUnauthorized());

            loginAs(email, "BrandNew99");
        } finally {
            cleanupUser(email);
        }
    }

    @Test
    @DisplayName("WP4-04: Forgot & Reset Password (lưu hash SHA-256, token 15 phút dùng 1 lần, không lộ token mặc định, chặn tài khoản khóa)")
    void testForgotAndResetPasswordSingleUseAndSecurity() throws Exception {
        String email = registerTempUser("wp4_reset", "InitialPass1");
        try {
            dangNhapServiceImpl.clearResetRateLimitWindows();
            dangNhapServiceImpl.setDevExposeResetLink(false);

            // Mặc định không lộ token/demoResetUrl và đồng nhất 200 với email không tồn tại / tài khoản bị khóa
            MvcResult neutralUnknown = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"khongtontai_" + System.nanoTime() + "@gmail.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn();
            assertFalse(neutralUnknown.getResponse().getContentAsString().contains("token="));

            // Tài khoản bị khóa ('locked@gmail.com') không sinh token trong DB
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"locked@gmail.com\"}"))
                    .andExpect(status().isOk());
            Map<String, Object> lockedRow = jdbcTemplate.queryForMap(
                    "SELECT reset_token FROM users WHERE email = 'locked@gmail.com'");
            assertNull(lockedRow.get("reset_token"));

            // Kích hoạt cờ demo dev trong phạm vi test để lấy resetUrl kiểm chứng luồng end-to-end
            dangNhapServiceImpl.setDevExposeResetLink(true);
            MvcResult forgotRes = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.demoResetUrl").exists())
                    .andReturn();

            String respBody = forgotRes.getResponse().getContentAsString();
            String tokenMarker = "token=";
            int idx = respBody.indexOf(tokenMarker);
            assertTrue(idx > 0);
            String rawToken = respBody.substring(idx + tokenMarker.length(), respBody.indexOf("\"", idx));

            // DB phải lưu SHA-256 hash chứ KHÔNG lưu rawToken dạng rõ
            String dbToken = jdbcTemplate.queryForObject(
                    "SELECT reset_token FROM users WHERE email = ?", String.class, email);
            assertNotNull(dbToken);
            assertNotEquals(rawToken, dbToken);
            assertEquals(sha256Hex(rawToken), dbToken);

            // Validate token hợp lệ & token rác
            mockMvc.perform(get("/api/auth/reset-password/validate").param("token", rawToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(true));
            mockMvc.perform(get("/api/auth/reset-password/validate").param("token", "invalid-token-123"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.valid").value(false));

            // Đặt lại mật khẩu mới
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/reset-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"ResetPass999\",\"confirmPassword\":\"ResetPass999\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Token phải bị xóa (dùng 1 lần) và không dùng lại được lần thứ 2
            Map<String, Object> cleared = jdbcTemplate.queryForMap(
                    "SELECT reset_token, reset_token_expires_at FROM users WHERE email = ?", email);
            assertNull(cleared.get("reset_token"));
            assertNull(cleared.get("reset_token_expires_at"));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/reset-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"AnotherPass9\",\"confirmPassword\":\"AnotherPass9\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"InitialPass1\"}"))
                    .andExpect(status().isUnauthorized());

            loginAs(email, "ResetPass999");
        } finally {
            dangNhapServiceImpl.setDevExposeResetLink(false);
            dangNhapServiceImpl.setClock(Clock.systemUTC());
            dangNhapServiceImpl.clearResetRateLimitWindows();
            cleanupUser(email);
        }
    }

    @Test
    @DisplayName("WP4-05: Reset token hết hạn sau 15 phút (Clock), token mới vô hiệu hóa token cũ và rate-limit 429 khi gửi quá 5 lần")
    void testResetTokenExpiryRotationAndRateLimit() throws Exception {
        String email = registerTempUser("wp4_clock", "ClockPass123");
        try {
            dangNhapServiceImpl.clearResetRateLimitWindows();
            dangNhapServiceImpl.setDevExposeResetLink(true);

            Instant t0 = Instant.parse("2026-12-09T10:00:00Z");
            dangNhapServiceImpl.setClock(Clock.fixed(t0, ZoneOffset.UTC));

            // Lần 1: tạo token1
            String res1 = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            String token1 = extractToken(res1);

            // Lần 2: tạo token2 -> vô hiệu hóa token1
            String res2 = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            String token2 = extractToken(res2);
            assertNotEquals(token1, token2);

            mockMvc.perform(get("/api/auth/reset-password/validate").param("token", token1))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.valid").value(false));

            // Tiến tới t0 + 16 phút -> token2 hết hạn
            dangNhapServiceImpl.setClock(Clock.fixed(t0.plus(16, ChronoUnit.MINUTES), ZoneOffset.UTC));
            mockMvc.perform(get("/api/auth/reset-password/validate").param("token", token2))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.valid").value(false));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/reset-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + token2 + "\",\"newPassword\":\"ExpiredPass1\",\"confirmPassword\":\"ExpiredPass1\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            // Kiểm tra giới hạn tối đa 5 yêu cầu trong cửa sổ 15 phút -> lần thứ 6 bị 429
            Instant t1 = t0.plus(20, ChronoUnit.MINUTES);
            dangNhapServiceImpl.setClock(Clock.fixed(t1, ZoneOffset.UTC));
            for (int i = 0; i < 5; i++) {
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

            assertThatResponseNeverLeaksSecret(res1);
        } finally {
            dangNhapServiceImpl.setDevExposeResetLink(false);
            dangNhapServiceImpl.setClock(Clock.systemUTC());
            dangNhapServiceImpl.clearResetRateLimitWindows();
            cleanupUser(email);
        }
    }

    @Test
    @DisplayName("WP4-06: Không ghi reset token vào log, chặn devResetUrl ở production, và trả 503 khi bật mail mà chưa tích hợp SMTP")
    void testNoTokenInLogsProdLockAndSmtpErrorHonesty() throws Exception {
        String email = registerTempUser("wp4_sec", "SecPass1234");
        Logger deliveryLogger = (Logger) LoggerFactory.getLogger(PasswordResetDeliveryService.class);
        Logger serviceLogger = (Logger) LoggerFactory.getLogger(DangNhapServiceImpl.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        deliveryLogger.addAppender(appender);
        serviceLogger.addAppender(appender);

        try {
            dangNhapServiceImpl.clearResetRateLimitWindows();
            dangNhapServiceImpl.setDevExposeResetLink(true);
            dangNhapServiceImpl.setAppEnv("dev");

            String devJson = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").exists())
                    .andReturn().getResponse().getContentAsString();
            String leakedDevToken = extractToken(devJson);

            // Kiểm tra mọi dòng log đều KHÔNG chứa token= hay chuỗi raw token
            for (ILoggingEvent ev : appender.list) {
                String msg = ev.getFormattedMessage();
                assertFalse(msg.contains("token="), "Log không được chứa URL có token=: " + msg);
                assertFalse(msg.contains(leakedDevToken), "Log không được chứa raw token: " + msg);
            }

            // Bật môi trường production qua appEnv = prod -> CHẶN cả demoResetUrl lẫn strictEmailCheck
            dangNhapServiceImpl.setAppEnv("prod");
            dangNhapServiceImpl.setStrictEmailCheck(true);
            String prodActiveBody = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();
            String prodLockedBody = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"locked@gmail.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();
            String prodUnknownBody = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"unknown_prod_probe@gmail.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist())
                    .andReturn().getResponse().getContentAsString();
            assertEquals(prodUnknownBody, prodActiveBody);
            assertEquals(prodUnknownBody, prodLockedBody);
            assertFalse(prodActiveBody.contains("token="));

            // Bật môi trường production qua Spring active profile 'production' -> cũng CHẶN demoResetUrl
            dangNhapServiceImpl.setAppEnv("dev");
            dangNhapServiceImpl.setStrictEmailCheck(false);
            MockEnvironment prodEnv = new MockEnvironment();
            prodEnv.setActiveProfiles("production");
            dangNhapServiceImpl.setEnvironment(prodEnv);
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").doesNotExist());

            // Bật mailEnabled=true khi pom.xml chưa tích hợp SMTP -> phải trả 503 đồng nhất (không giả lập 200 OK)
            dangNhapServiceImpl.setEnvironment(springEnvironment);
            passwordResetDeliveryService.setMailEnabled(true);
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.serviceUnavailable").value(true));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"unknown_smtp_probe@gmail.com\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.success").value(false));
        } finally {
            deliveryLogger.detachAppender(appender);
            serviceLogger.detachAppender(appender);
            appender.stop();
            passwordResetDeliveryService.setMailEnabled(false);
            dangNhapServiceImpl.setAppEnv("dev");
            dangNhapServiceImpl.setStrictEmailCheck(false);
            dangNhapServiceImpl.setEnvironment(springEnvironment);
            dangNhapServiceImpl.setDevExposeResetLink(false);
            dangNhapServiceImpl.clearResetRateLimitWindows();
            cleanupUser(email);
        }
    }

    private String extractToken(String json) {
        int idx = json.indexOf("token=");
        assertTrue(idx > 0);
        return json.substring(idx + 6, json.indexOf("\"", idx));
    }

    private void assertThatResponseNeverLeaksSecret(String json) {
        assertFalse(json.contains("$2a$"));
        assertFalse(json.contains("$2b$"));
    }
}
