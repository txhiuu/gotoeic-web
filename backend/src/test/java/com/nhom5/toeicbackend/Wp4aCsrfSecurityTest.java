package com.nhom5.toeicbackend;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jayway.jsonpath.JsonPath;
import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.config.CsrfInterceptor;
import com.nhom5.toeicbackend.controller.AuthController;
import com.nhom5.toeicbackend.service.DangNhapServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Bộ kiểm thử chuyên biệt WP-4A: Bảo vệ CSRF (Synchronizer Token Pattern tương thích HttpSession).
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp4aCsrfSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DangNhapServiceImpl dangNhapServiceImpl;

    private String registerTempStudent(String prefix, String password) throws Exception {
        String email = prefix + "_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"fullName\":\"CSRF Tester\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        return email;
    }

    private void cleanupUser(String email) {
        jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
        jdbcTemplate.update("DELETE FROM users WHERE email = ?", email);
    }

    @Test
    @DisplayName("WP4A-01: GET /api/auth/csrf cấp token cho khách, CORS cho phép X-CSRF-TOKEN, từ chối token trên URL & không log token")
    void testCsrfEndpointCorsAndNoUrlOrLogLeak() throws Exception {
        Logger authLogger = (Logger) LoggerFactory.getLogger(AuthController.class);
        Logger csrfLogger = (Logger) LoggerFactory.getLogger(CsrfInterceptor.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        authLogger.addAppender(appender);
        csrfLogger.addAppender(appender);

        try {
            MockHttpSession guestSession = new MockHttpSession();
            MvcResult res1 = mockMvc.perform(get("/api/auth/csrf").session(guestSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                    .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                    .andReturn();

            String token1 = JsonPath.read(res1.getResponse().getContentAsString(), "$.csrfToken");
            assertTrue(token1.length() >= 32, "CSRF token phải đủ độ dài entropy");

            // Gọi lại trên cùng HttpSession -> giữ nguyên token hiện tại của phiên
            String token2 = CsrfTestSupport.fetchToken(mockMvc, guestSession);
            assertEquals(token1, token2);

            // CORS preflight chấp nhận X-CSRF-TOKEN và PATCH/POST/PUT/DELETE
            mockMvc.perform(options("/api/auth/login")
                            .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type, X-CSRF-TOKEN"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("X-CSRF-TOKEN")))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

            // Đưa token qua query param URL nhưng không có header X-CSRF-TOKEN -> VẪN BỊ CHẶN 403
            mockMvc.perform(post("/api/auth/login")
                            .session(guestSession)
                            .param("csrfToken", token1)
                            .param("_csrf", token1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"student@gmail.com\",\"password\":\"123456\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            // Token không được xuất hiện trong log
            for (ILoggingEvent ev : appender.list) {
                assertFalse(ev.getFormattedMessage().contains(token1),
                        "CSRF token không bao giờ được ghi vào log");
            }
        } finally {
            authLogger.detachAppender(appender);
            csrfLogger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    @DisplayName("WP4A-02: Mọi request POST/PUT/PATCH/DELETE thiếu CSRF token đều trả HTTP 403 (bao gồm Login, Register, Student, Admin)")
    void testMissingCsrfTokenReturns403AcrossAllMutatingEndpoints() throws Exception {
        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
        CsrfTestSupport.CsrfSession anon = CsrfTestSupport.startAnonymousSession(mockMvc);

        // Chưa đăng nhập nhưng gửi thiếu header hoặc header rỗng
        mockMvc.perform(post("/api/auth/login").session(anon.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@gmail.com\",\"password\":\"123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/auth/login").session(anon.session())
                        .header(CsrfTestSupport.CSRF_HEADER, "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@gmail.com\",\"password\":\"123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/auth/register").session(anon.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"no_csrf@gmail.com\",\"password\":\"MatKhau123\",\"fullName\":\"No Csrf\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/auth/forgot-password").session(anon.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@gmail.com\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/auth/reset-password").session(anon.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"newPassword\":\"MatKhau123\",\"confirmPassword\":\"MatKhau123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/dangnhap/kiemTraDangNhap").session(anon.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@gmail.com\",\"matKhau\":\"123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        // Đã đăng nhập Student nhưng thiếu CSRF token -> vẫn bị chặn 403
        mockMvc.perform(put("/api/auth/profile").session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Hacker Name\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/auth/change-password").session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"123456\",\"newPassword\":\"MatKhauMoi1\",\"confirmPassword\":\"MatKhauMoi1\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/exam/submit").session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"answers\":{\"1\":\"A\"}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/history").session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":2,\"examId\":1,\"totalCorrect\":1,\"totalQuestions\":2}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(post("/api/auth/logout").session(studentSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        // Đã đăng nhập Admin nhưng thiếu CSRF token -> bị chặn 403 trên POST/PUT/PATCH/DELETE
        mockMvc.perform(post("/api/questions").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"content\":\"Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(put("/api/questions/1").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"content\":\"Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(patch("/api/exams/1").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Patch Test\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        mockMvc.perform(delete("/api/exams/1").session(adminSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));
    }

    @Test
    @DisplayName("WP4A-03: Request có CSRF token sai (khác chuỗi hoặc lệch 1 ký tự) đều trả HTTP 403")
    void testInvalidCsrfTokenReturns403() throws Exception {
        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

        String validStudentToken = CsrfTestSupport.fetchToken(mockMvc, studentSession);
        char flippedFirst = validStudentToken.charAt(0) == 'a' ? 'b' : 'a';
        String oneCharTamperedToken = flippedFirst + validStudentToken.substring(1);

        // Sai lệch 1 ký tự cùng độ dài -> 403
        mockMvc.perform(put("/api/auth/profile")
                        .session(studentSession)
                        .header(CsrfTestSupport.CSRF_HEADER, oneCharTamperedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Tampered\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        // Chuỗi sai khác độ dài -> 403
        mockMvc.perform(post("/api/questions")
                        .session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "invalid-short-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"content\":\"Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));
    }

    @Test
    @DisplayName("WP4A-04: Session hết hạn, chưa có session, hoặc session không chứa CSRF token đều bị từ chối 403")
    void testExpiredOrTokenlessSessionRejected403() throws Exception {
        // 1. Không có session nhưng giả mạo header X-CSRF-TOKEN -> 403
        mockMvc.perform(post("/api/auth/login")
                        .header(CsrfTestSupport.CSRF_HEADER, "forged-token-without-session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@gmail.com\",\"password\":\"123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        // 2. Có session nhưng không chứa attribute csrfToken -> 403
        MockHttpSession sessionWithoutToken = new MockHttpSession();
        sessionWithoutToken.setAttribute(AuthSessionHelper.ATTR_USER_ID, 2);
        sessionWithoutToken.setAttribute(AuthSessionHelper.ATTR_USER_ROLE, "STUDENT");
        mockMvc.perform(put("/api/auth/profile")
                        .session(sessionWithoutToken)
                        .header(CsrfTestSupport.CSRF_HEADER, "arbitrary-header")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"No Session Token\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        // 3. Session đã bị vô hiệu hóa (mô phỏng hết hạn / sau đăng xuất) -> 403
        MockHttpSession expiredSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
        String oldToken = CsrfTestSupport.fetchToken(mockMvc, expiredSession);
        expiredSession.invalidate();

        mockMvc.perform(put("/api/auth/profile")
                        .session(expiredSession)
                        .header(CsrfTestSupport.CSRF_HEADER, oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"After Expiry\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));
    }

    @Test
    @DisplayName("WP4A-05: Login, Change Password và Logout làm mới CSRF token & xoay/hủy sessionId đúng vòng đời")
    void testTokenRotationAndSessionLifecycleOnLoginChangePasswordLogout() throws Exception {
        String email = registerTempStudent("wp4a_rot", "InitialPass1");
        try {
            // 1. Phiên khách ban đầu
            CsrfTestSupport.CsrfSession anon = CsrfTestSupport.startAnonymousSession(mockMvc);
            MockHttpSession session = anon.session();
            String sessionId0 = session.getId();
            String csrf0 = anon.token();

            // 2. Đăng nhập thành công -> đổi sessionId và đổi CSRF token
            MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                            .session(session)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf0)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"InitialPass1\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andReturn();

            MockHttpSession postLoginSession = (MockHttpSession) loginRes.getRequest().getSession(false);
            assertNotNull(postLoginSession);
            String sessionId1 = postLoginSession.getId();
            assertNotEquals(sessionId0, sessionId1, "Login phải đổi sessionId chống session fixation");

            // Token cũ csrf0 không còn hợp lệ ngay sau login -> 403
            mockMvc.perform(put("/api/auth/profile")
                            .session(postLoginSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf0)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Stale PreLogin Token\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            // Lấy CSRF token mới csrf1 từ /api/auth/csrf -> PUT /profile thành công
            String csrf1 = CsrfTestSupport.fetchToken(mockMvc, postLoginSession);
            assertNotEquals(csrf0, csrf1, "Login phải xoay mới CSRF token");
            mockMvc.perform(put("/api/auth/profile")
                            .session(postLoginSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"After Login Name\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.fullName").value("After Login Name"));

            // 3. Đổi mật khẩu thành công -> đổi sessionId và đổi CSRF token
            MvcResult changePwRes = mockMvc.perform(post("/api/auth/change-password")
                            .session(postLoginSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"InitialPass1\",\"newPassword\":\"RotatedPass2\",\"confirmPassword\":\"RotatedPass2\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andReturn();

            MockHttpSession postChangePwSession = (MockHttpSession) changePwRes.getRequest().getSession(false);
            assertNotNull(postChangePwSession);
            String sessionId2 = postChangePwSession.getId();
            assertNotEquals(sessionId1, sessionId2, "Change Password phải đổi sessionId");

            // Token cũ csrf1 bị từ chối sau Change Password -> 403
            mockMvc.perform(put("/api/auth/profile")
                            .session(postChangePwSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Stale PrePw Token\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            String csrf2 = CsrfTestSupport.fetchToken(mockMvc, postChangePwSession);
            assertNotEquals(csrf1, csrf2, "Change Password phải xoay mới CSRF token");

            // PUT /profile với csrf2 hoạt động bình thường
            mockMvc.perform(put("/api/auth/profile")
                            .session(postChangePwSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf2)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"After ChangePw Name\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.fullName").value("After ChangePw Name"));

            // 4. Logout -> vô hiệu hóa session & token cũ, xóa cookie JSESSIONID
            mockMvc.perform(post("/api/auth/logout")
                            .session(postChangePwSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf2))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

            assertTrue(postChangePwSession.isInvalid(), "Logout phải invalidate HttpSession");

            mockMvc.perform(get("/api/auth/me").session(postChangePwSession))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(put("/api/auth/profile")
                            .session(postChangePwSession)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf2)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"After Logout\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            // 5. Xin CSRF token mới sau logout & kiểm chứng DangNhapController cũng xoay token khi login
            CsrfTestSupport.CsrfSession freshAfterLogout = CsrfTestSupport.startAnonymousSession(mockMvc);
            assertNotEquals(csrf2, freshAfterLogout.token());
            MvcResult dnLogin = mockMvc.perform(post("/api/dangnhap/kiemTraDangNhap")
                            .session(freshAfterLogout.session())
                            .header(CsrfTestSupport.CSRF_HEADER, freshAfterLogout.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"matKhau\":\"RotatedPass2\"}"))
                    .andExpect(status().isOk())
                    .andReturn();
            String csrfAfterDnLogin = CsrfTestSupport.fetchToken(
                    mockMvc, (MockHttpSession) dnLogin.getRequest().getSession(false));
            assertNotEquals(freshAfterLogout.token(), csrfAfterDnLogin);
        } finally {
            cleanupUser(email);
        }
    }

    @Test
    @DisplayName("WP4A-06: Các luồng Register, Forgot/Reset Password, Profile và Admin CRUD hoạt động đầy đủ với X-CSRF-TOKEN hợp lệ")
    void testEndToEndBusinessFlowsWithValidCsrf() throws Exception {
        String email = registerTempStudent("wp4a_e2e", "E2ePass123");
        try {
            dangNhapServiceImpl.clearResetRateLimitWindows();
            dangNhapServiceImpl.setDevExposeResetLink(true);

            // Forgot Password + Reset Password với CSRF hợp lệ
            MvcResult forgotRes = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/forgot-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.demoResetUrl").exists())
                    .andReturn();
            String forgotJson = forgotRes.getResponse().getContentAsString();
            String rawToken = forgotJson.substring(forgotJson.indexOf("token=") + 6, forgotJson.indexOf("\"", forgotJson.indexOf("token=")));

            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/reset-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"ResetE2e99\",\"confirmPassword\":\"ResetE2e99\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Login với mật khẩu mới + Update Profile
            MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, email, "ResetE2e99");
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, put("/api/auth/profile"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Hoc Vien Hoan Chinh\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.fullName").value("Hoc Vien Hoan Chinh"));

            // Admin CRUD đầy đủ với CSRF hợp lệ
            MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
            String examTitle = "WP4A CSRF Exam " + System.nanoTime();
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"" + examTitle + "\",\"description\":\"CSRF CRUD\",\"durationMinutes\":60}"))
                    .andExpect(status().isCreated());
            Integer examId = jdbcTemplate.queryForObject("SELECT id FROM exams WHERE title = ?", Integer.class, examTitle);
            assertNotNull(examId);

            String qContent = "WP4A CSRF Q " + System.nanoTime();
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":" + examId + ",\"content\":\"" + qContent + "\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\",\"part\":\"Part 5\"}"))
                    .andExpect(status().isOk());
            Integer qId = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE content = ?", Integer.class, qContent);
            assertNotNull(qId);

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/questions/" + qId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":" + examId + ",\"content\":\"" + qContent + " Updated\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"B\",\"part\":\"Part 5\"}"))
                    .andExpect(status().isOk());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/" + qId)))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession,
                            delete("/api/questions/" + qId + "/exams/" + examId)))
                    .andExpect(status().isOk());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/" + qId)))
                    .andExpect(status().isOk());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/exams/" + examId)))
                    .andExpect(status().isOk());
        } finally {
            dangNhapServiceImpl.setDevExposeResetLink(false);
            dangNhapServiceImpl.clearResetRateLimitWindows();
            cleanupUser(email);
        }
    }
}
