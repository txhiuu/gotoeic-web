package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Bộ kiểm thử toàn diện cho WP-2:
 * - Bảo mật đáp án TOEIC (Guest/Student vs Admin vs Sau nộp bài)
 * - Authentication & HttpSession (/api/auth/*, /api/dangnhap/*, logout, session restore)
 * - Chống brute-force 3 lần sai -> khóa 5 phút HTTP 429 lưu trong CSDL
 * - Phân quyền Admin & cô lập dữ liệu cá nhân (IDOR)
 * - Cấu hình bảo mật môi trường & CORS
 * - Nghiệp vụ nộp bài (answers null/rỗng, auto-submit hết giờ, đề không tồn tại, chống trùng lặp, chấm điểm & lưu DB)
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp2SecurityAndExamTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String createTempStudent(String prefix, String password) throws Exception {
        String email = prefix + "_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"fullName\":\"Test User\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        return email;
    }

    private void cleanupUserByEmail(String email) {
        jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
        jdbcTemplate.update("DELETE FROM users WHERE email = ?", email);
    }

    private MockHttpSession loginAndGetSession(String endpoint, String email, String passwordField, String password) throws Exception {
        MvcResult result = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post(endpoint))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"" + passwordField + "\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session, "Phải tạo HttpSession khi đăng nhập thành công");
        return session;
    }

    // 1. Đăng nhập hợp lệ + DangNhapController tạo session + khôi phục GET /api/auth/me
    @Test
    @DisplayName("WP2-01: Đăng nhập hợp lệ trên /api/auth/login & /api/dangnhap/kiemTraDangNhap tạo HttpSession và khôi phục /me")
    void testValidLoginAndDangNhapSessionParity() throws Exception {
        String email = createTempStudent("wp2_valid", "MatKhau123");
        try {
            // Kiểm tra đăng nhập không phân biệt chữ hoa/thường & đồng bộ DangNhapController tạo HttpSession
            MockHttpSession dnSession = loginAndGetSession(
                    "/api/dangnhap/kiemTraDangNhap", email.toUpperCase(), "matKhau", "MatKhau123");

            mockMvc.perform(get("/api/auth/me").session(dnSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(true))
                    .andExpect(jsonPath("$.email").value(email))
                    .andExpect(jsonPath("$.role").value("STUDENT"));

            MockHttpSession authSession = loginAndGetSession("/api/auth/login", email, "password", "MatKhau123");
            mockMvc.perform(get("/api/auth/me").session(authSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(true))
                    .andExpect(jsonPath("$.role").value("STUDENT"));
        } finally {
            cleanupUserByEmail(email);
        }
    }

    // 2. Đăng nhập sai mật khẩu + Reset bộ đếm khi đăng nhập đúng trước ngưỡng 3 lần
    @Test
    @DisplayName("WP2-02: Sai mật khẩu trả 401 kèm số lần còn lại; đăng nhập đúng reset bộ đếm")
    void testWrongPasswordAndCounterResetOnSuccess() throws Exception {
        String email = createTempStudent("wp2_wrong", "PassChuan1");
        try {
            // Sai lần 1 -> 401, còn 2 lần
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"sai_lan_1\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.locked").value(false))
                    .andExpect(jsonPath("$.soLanSaiConLai").value(2));

            // Sai lần 2 -> 401, còn 1 lần
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"sai_lan_2\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.locked").value(false))
                    .andExpect(jsonPath("$.soLanSaiConLai").value(1));

            assertEquals(2, jdbcTemplate.queryForObject(
                    "SELECT failed_attempts FROM login_attempts WHERE email = ?", Integer.class, email));

            // Đăng nhập đúng ở lần thứ 3 -> 200 & xóa bộ đếm sai trong CSDL
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"PassChuan1\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM login_attempts WHERE email = ?", Integer.class, email));
        } finally {
            cleanupUserByEmail(email);
        }
    }

    // 3, 4, 5. Sai mật khẩu 3 lần -> HTTP 429, khóa đúng tài khoản trong 5 phút, không ảnh hưởng tài khoản khác, hết hạn mở lại
    @Test
    @DisplayName("WP2-03/04/05: Sai 3 lần nhận HTTP 429, từ chối cả mật khẩu đúng khi đang khóa, tự mở sau khi hết thời gian khóa")
    void testBruteForceLockout429AndExpiryRecovery() throws Exception {
        String targetEmail = createTempStudent("wp2_bf_target", "SecretPass99");
        String innocentEmail = createTempStudent("wp2_bf_other", "Innocent99");
        try {
            // Lần 1 & 2 sai -> 401
            for (int i = 1; i <= 2; i++) {
                mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + targetEmail + "\",\"password\":\"wrong_" + i + "\"}"))
                        .andExpect(status().isUnauthorized());
            }

            // Lần 3 sai -> kích hoạt khóa 5 phút và trả HTTP 429
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + targetEmail + "\",\"password\":\"wrong_3\"}"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.locked").value(true))
                    .andExpect(jsonPath("$.soLanSaiConLai").value(0))
                    .andExpect(jsonPath("$.lockedSeconds").value(300));

            // Trạng thái khóa được lưu bền vững trong CSDL (không chỉ RAM)
            Map<String, Object> dbLock = jdbcTemplate.queryForMap(
                    "SELECT failed_attempts, locked_until FROM login_attempts WHERE email = ?", targetEmail);
            assertEquals(3, ((Number) dbLock.get("failed_attempts")).intValue());
            assertNotNull(dbLock.get("locked_until"));

            // Tài khoản khác KHÔNG bị ảnh hưởng
            loginAndGetSession("/api/auth/login", innocentEmail, "password", "Innocent99");

            // Case 4: Đăng nhập trong thời gian đang bị khóa KỂ CẢ mật khẩu ĐÚNG vẫn bị chặn HTTP 429
            CsrfTestSupport.CsrfSession blockedCsrf = CsrfTestSupport.startAnonymousSession(mockMvc);
            MvcResult blockedAttempt = mockMvc.perform(post("/api/auth/login")
                            .session(blockedCsrf.session())
                            .header(CsrfTestSupport.CSRF_HEADER, blockedCsrf.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + targetEmail + "\",\"password\":\"SecretPass99\"}"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.locked").value(true))
                    .andExpect(jsonPath("$.success").value(false))
                    .andReturn();
            assertNull(blockedAttempt.getRequest().getSession(false).getAttribute(
                    com.nhom5.toeicbackend.config.AuthSessionHelper.ATTR_USER_ID));

            // DangNhapController cũng tuân thủ khóa 429
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/dangnhap/kiemTraDangNhap"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + targetEmail + "\",\"matKhau\":\"SecretPass99\"}"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.locked").value(true));

            // Case 5: Mô phỏng hết 5 phút khóa (locked_until lùi về quá khứ 10 giây)
            jdbcTemplate.update(
                    "UPDATE login_attempts SET locked_until = ? WHERE email = ?",
                    Timestamp.from(Instant.now().minusSeconds(10)), targetEmail);

            // Đăng nhập lại với mật khẩu đúng sau khi hết hạn -> 200 OK & xóa khóa trong DB
            loginAndGetSession("/api/auth/login", targetEmail, "password", "SecretPass99");
            assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM login_attempts WHERE email = ?", Integer.class, targetEmail));
        } finally {
            cleanupUserByEmail(targetEmail);
            cleanupUserByEmail(innocentEmail);
        }
    }

    // 6, 7. Guest không truy cập API Admin; Student không CRUD Admin
    @Test
    @DisplayName("WP2-06/07: Guest và Student bị chặn 403 trên tất cả API /api/admin/** và thao tác ghi Admin")
    void testAdminApiAndCrudRbacAuthorization() throws Exception {
        // Guest bị 403 trên toàn bộ endpoint /api/admin/**
        mockMvc.perform(get("/api/admin/statistics")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions/1")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users")).andExpect(status().isForbidden());

        MockHttpSession studentSession = loginAndGetSession("/api/auth/login", "student@gmail.com", "password", "123456");

        // Student bị 403 trên endpoint Admin & CRUD đề/câu hỏi
        mockMvc.perform(get("/api/admin/statistics").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, put("/api/exams/1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hack\",\"description\":\"x\",\"durationMinutes\":60}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, delete("/api/exams/1")))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/questions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"content\":\"Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\"}"))
                .andExpect(status().isForbidden());
    }

    // 8, 9. Guest & Student không nhận correctAnswer/explanation trước khi nộp bài; Admin xem được đáp án
    @Test
    @DisplayName("WP2-08/09: Guest & Student không nhận correctAnswer trước khi nộp bài; Admin xem được đầy đủ đáp án")
    void testAnswerSecurityLearnerVsAdmin() throws Exception {
        MockHttpSession studentSession = loginAndGetSession("/api/auth/login", "student@gmail.com", "password", "123456");

        // Guest & Student kiểm tra cả 4 endpoint: /api/exams/1, /api/exam/info/1, /api/questions, /api/questions/1
        for (String endpoint : new String[]{"/api/exams/1", "/api/exam/info/1"}) {
            mockMvc.perform(get(endpoint))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist())
                    .andExpect(jsonPath("$.questions[0].explanation").doesNotExist());

            mockMvc.perform(get(endpoint).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist())
                    .andExpect(jsonPath("$.questions[0].explanation").doesNotExist());
        }

        mockMvc.perform(get("/api/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].correctAnswer").doesNotExist())
                .andExpect(jsonPath("$[0].explanation").doesNotExist());
        mockMvc.perform(get("/api/questions/1").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswer").doesNotExist())
                .andExpect(jsonPath("$.explanation").doesNotExist());

        // Admin xem được đáp án đúng & giải thích qua cả endpoint /api/admin/** và session ADMIN trên /api/questions*
        MockHttpSession adminSession = loginAndGetSession("/api/auth/login", "admin@gmail.com", "password", "123456");
        mockMvc.perform(get("/api/admin/questions").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].correctAnswer").value("A"))
                .andExpect(jsonPath("$[0].explanation").isNotEmpty());
        mockMvc.perform(get("/api/admin/exams/1").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].correctAnswer").value("A"))
                .andExpect(jsonPath("$.questions[0].explanation").isNotEmpty());
        mockMvc.perform(get("/api/questions/1").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswer").value("A"));
    }

    // 10. Sinh viên chỉ xem được lịch sử của mình (IDOR check cả list và detail)
    @Test
    @DisplayName("WP2-10: Sinh viên chỉ xem được lịch sử làm bài của chính mình (401/403 khi truy cập chéo)")
    void testStudentHistoryIsolation() throws Exception {
        // Guest bị 401
        mockMvc.perform(get("/api/history").param("userId", "2")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/history/1")).andExpect(status().isUnauthorized());

        // Đăng nhập other@gmail.com (id = 4) cố đọc lịch sử của student@gmail.com (id = 2) -> 403
        MockHttpSession otherSession = loginAndGetSession("/api/auth/login", "other@gmail.com", "password", "matkhau_rieng");
        mockMvc.perform(get("/api/history").session(otherSession).param("userId", "2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
        mockMvc.perform(get("/api/history/1").session(otherSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        // Chính chủ student (id = 2) xem được bình thường (kể cả khi bỏ query param userId)
        MockHttpSession studentSession = loginAndGetSession("/api/auth/login", "student@gmail.com", "password", "123456");
        mockMvc.perform(get("/api/history").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2));
        mockMvc.perform(get("/api/history/1").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.userId").value(2));
    }

    // 11. Đăng xuất vô hiệu hóa session và xóa cookie JSESSIONID
    @Test
    @DisplayName("WP2-11: Đăng xuất thành công, hủy HttpSession và vô hiệu cookie JSESSIONID")
    void testLogoutInvalidatesSessionAndCookie() throws Exception {
        MockHttpSession adminSession = loginAndGetSession("/api/auth/login", "admin@gmail.com", "password", "123456");

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/auth/logout")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));

        mockMvc.perform(get("/api/auth/me").session(adminSession))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.authenticated").value(false));
        mockMvc.perform(get("/api/admin/statistics").session(adminSession))
                .andExpect(status().isForbidden());
    }

    // 12, 13, 14. Nộp bài answers null/rỗng, đề không tồn tại, hết giờ autoSubmit, chống trùng submissionId, lưu lịch sử & không mất lịch sử cũ
    @Test
    @DisplayName("WP2-12/13/14: Xử lý answers null/rỗng, đề không tồn tại, đáp án sai định dạng, chấm điểm & bảo toàn lịch sử")
    void testSubmitValidationGradingAndIdempotency() throws Exception {
        MockHttpSession studentSession = loginAndGetSession("/api/auth/login", "student@gmail.com", "password", "123456");
        int initialHistoryCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class);

        // Case 12a: answers null (thiếu/null khi tự bấm nộp) -> 400
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"answers\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Case 12b: answers rỗng khi tự bấm nộp -> 400
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"answers\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Case 12c: Đáp án sai định dạng -> 400
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"answers\":{\"1\":\"E\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Case 13: Đề thi không tồn tại -> 404
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":99999,\"answers\":{\"1\":\"A\"}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));

        // Case 13b: Đề thi tồn tại nhưng chưa có câu hỏi -> 400 (không chấm thành 10 điểm giả)
        String emptyExamTitle = "WP2 Empty Exam " + System.nanoTime();
        jdbcTemplate.update("INSERT INTO exams (title, description, duration_minutes) VALUES (?, ?, ?)",
                emptyExamTitle, "Empty exam", 30);
        Integer emptyExamId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE title = ?", Integer.class, emptyExamTitle);
        try {
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":" + emptyExamId + ",\"answers\":{},\"autoSubmit\":true}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        } finally {
            jdbcTemplate.update("DELETE FROM exams WHERE id = ?", emptyExamId);
        }

        // Không tạo bản ghi rác sau các lỗi trên
        assertEquals(initialHistoryCount, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class));

        // Case 12d: Hết giờ tự động nộp (autoSubmit=true) với answers null -> chấm 0 điểm & lưu lịch sử
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examId\":1,\"answers\":null,\"autoSubmit\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.score").value(0.0))
                .andExpect(jsonPath("$.scoreToeic").value(0))
                .andExpect(jsonPath("$.totalCorrect").value(0));

        assertEquals(initialHistoryCount + 1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class));

        // Case 14: Nộp bài đúng 1/2 câu + có submissionId -> chấm đúng, trả lời giải, lưu DB & chống trùng khi retry cùng submissionId
        String submissionToken = "wp2_sub_" + System.nanoTime();
        String submitPayload = "{\"examId\":1,\"answers\":{\"1\":\"A\",\"2\":\"C\"},\"submissionId\":\"" + submissionToken + "\"}";

        String resJson = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalCorrect").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(2))
                .andExpect(jsonPath("$.score").value(5.0))
                .andExpect(jsonPath("$.correctAnswers['1']").value("A"))
                .andExpect(jsonPath("$.explanations['1']").isNotEmpty())
                .andExpect(jsonPath("$.details.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        Integer newResultId = JsonPath.read(resJson, "$.resultId");
        assertNotNull(newResultId);
        assertEquals(initialHistoryCount + 2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class));
        assertEquals(2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ?", Integer.class, newResultId));

        // Gửi lặp lại cùng submissionId -> không tạo thêm dòng mới trong exam_results
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicateIgnored").value(true))
                .andExpect(jsonPath("$.resultId").value(newResultId));

        assertEquals(initialHistoryCount + 2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class));

        // Bảo toàn lịch sử thi cũ (bản ghi id = 1 của data.sql vẫn nguyên vẹn)
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE id = 1 AND user_id = 2 AND exam_id = 1", Integer.class));

        // Alias Sequence Diagram /api/nopbai/info/1 cũng ẩn đáp án và hoạt động
        mockMvc.perform(get("/api/nopbai/info/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist());
    }

    // 15. Kiểm tra CORS chặn origin lạ & cấu hình application.properties không hardcode password
    @Test
    @DisplayName("WP2-SEC: CORS từ chối origin bên ngoài không tin cậy và application.properties dùng biến môi trường")
    void testCorsRejectsUntrustedOriginAndNoHardcodedSecret() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://evil-attacker.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());

        String mainProps = Files.readString(Path.of("src/main/resources/application.properties"));
        String pwLine = mainProps.lines()
                .filter(line -> line.trim().startsWith("spring.datasource.password="))
                .findFirst()
                .orElse("");
        assertTrue(pwLine.contains("${DB_PASSWORD"), "Phải cấu hình DB password qua biến môi trường ${DB_PASSWORD}");
        assertFalse(pwLine.replace("${DB_PASSWORD:}", "").contains("2005"), "Không được hardcode mật khẩu DB thật trong application.properties");
    }
}
