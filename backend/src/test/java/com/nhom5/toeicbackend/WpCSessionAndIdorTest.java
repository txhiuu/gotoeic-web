package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Bộ kiểm thử bảo mật WP-C – Session Authentication, Authorization & IDOR:
 * - Kiểm tra users.is_active & users.role trực tiếp từ DB trên mọi request xác thực
 * - Thu hồi ngay HttpSession cũ khi tài khoản bị khóa hoặc thay đổi quyền
 * - Cô lập hoàn toàn IDOR giữa hai học viên trên History, Exam Results, Exam Drafts,
 *   Speaking Submissions, Writing Submissions, Recording Media và Profile
 * - Xác minh cả HTTP response lẫn trạng thái Database
 */
@SpringBootTest
@AutoConfigureMockMvc
class WpCSessionAndIdorTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private int registerStudent(String prefix, String fullName, String password) throws Exception {
        String email = prefix + "_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","fullName":"%s"}
                                """.formatted(email, password, fullName)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Integer.class, email);
        assertNotNull(id);
        return id;
    }

    private String emailOf(int userId) {
        return jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
    }

    private void cleanupUserById(Integer userId) {
        if (userId == null) return;
        String email = jdbcTemplate.query(
                "SELECT email FROM users WHERE id = ?",
                rs -> rs.next() ? rs.getString("email") : null,
                userId
        );
        jdbcTemplate.update("DELETE FROM speaking_submissions WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM writing_submissions WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM exam_drafts WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM exam_results WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM media_assets WHERE uploaded_by = ?", userId);
        if (email != null) {
            jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
        }
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
    }

    private void cleanupExamAndQuestions(Integer examId, List<Integer> questionIds) {
        if (examId != null) {
            jdbcTemplate.update("DELETE FROM speaking_submissions WHERE exam_id = ?", examId);
            jdbcTemplate.update("DELETE FROM writing_submissions WHERE exam_id = ?", examId);
            jdbcTemplate.update("DELETE FROM exam_drafts WHERE exam_id = ?", examId);
            jdbcTemplate.update("DELETE FROM exam_results WHERE exam_id = ?", examId);
            jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", examId);
            jdbcTemplate.update("DELETE FROM exams WHERE id = ?", examId);
        }
        if (questionIds != null) {
            for (Integer qid : questionIds) {
                jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
            }
        }
    }

    @Test
    @DisplayName("WPC-01: Khóa tài khoản Student trong DB làm vô hiệu Session cũ ngay lập tức trên mọi endpoint")
    void testLockedStudentSessionInvalidatedImmediatelyAcrossEndpoints() throws Exception {
        Integer studentId = registerStudent("wpc_lock_stu", "Locked Student", "StudentPass1");
        String email = emailOf(studentId);
        try {
            // 1. Đăng nhập + tạo dữ liệu lịch sử & draft hợp lệ
            MockHttpSession sessionMe = CsrfTestSupport.loginWithCsrf(mockMvc, email, "StudentPass1");
            MockHttpSession sessionProfile = CsrfTestSupport.loginWithCsrf(mockMvc, email, "StudentPass1");
            MockHttpSession sessionHistory = CsrfTestSupport.loginWithCsrf(mockMvc, email, "StudentPass1");
            MockHttpSession sessionDraft = CsrfTestSupport.loginWithCsrf(mockMvc, email, "StudentPass1");
            MockHttpSession sessionSubmit = CsrfTestSupport.loginWithCsrf(mockMvc, email, "StudentPass1");

            MvcResult submitRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionSubmit, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":1,\"answers\":{\"1\":\"A\",\"2\":\"A\"}}"))
                    .andExpect(status().isOk())
                    .andReturn();
            Integer resultId = ((Number) JsonPath.read(submitRes.getResponse().getContentAsString(), "$.resultId")).intValue();

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionDraft, put("/api/exam/1/draft"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"draftKey\":\"WPC_LOCK_DRAFT\",\"answers\":{\"1\":\"A\"}}"))
                    .andExpect(status().isOk());

            int resultsBefore = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentId);

            // 2. Khóa tài khoản trực tiếp trong Database
            jdbcTemplate.update("UPDATE users SET is_active = FALSE WHERE id = ?", studentId);
            assertEquals(Boolean.FALSE, jdbcTemplate.queryForObject(
                    "SELECT is_active FROM users WHERE id = ?", Boolean.class, studentId));

            // 3. Session cũ phải bị chặn 401 và invalidated ngay ở lần gọi kế tiếp
            mockMvc.perform(get("/api/auth/me").session(sessionMe))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.authenticated").value(false));
            assertTrue(sessionMe.isInvalid(), "Session cũ gọi /api/auth/me phải bị invalidate");

            mockMvc.perform(get("/api/auth/profile").session(sessionProfile))
                    .andExpect(status().isUnauthorized());
            assertTrue(sessionProfile.isInvalid(), "Session cũ gọi /api/auth/profile phải bị invalidate");

            mockMvc.perform(get("/api/history").session(sessionHistory))
                    .andExpect(status().isUnauthorized());
            assertTrue(sessionHistory.isInvalid(), "Session cũ gọi /api/history phải bị invalidate");

            mockMvc.perform(get("/api/history/" + resultId + "/details").session(sessionHistory))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/exam/1/draft?draftKey=WPC_LOCK_DRAFT").session(sessionDraft))
                    .andExpect(status().isUnauthorized());
            assertTrue(sessionDraft.isInvalid(), "Session cũ gọi /api/exam/1/draft phải bị invalidate");

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionSubmit, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":1,\"answers\":{\"1\":\"A\",\"2\":\"A\"}}"))
                    .andExpect(status().isUnauthorized());
            assertTrue(sessionSubmit.isInvalid(), "Session cũ gọi /api/exam/submit phải bị invalidate");
            assertEquals(resultsBefore, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentId));

            // Đăng nhập lại khi bị khóa vẫn thất bại 401
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"StudentPass1\"}"))
                    .andExpect(status().isUnauthorized());
        } finally {
            cleanupUserById(studentId);
        }
    }

    @Test
    @DisplayName("WPC-02: Khóa tài khoản Admin trong DB làm mất quyền AdminInterceptor & API ngay lập tức")
    void testLockedAdminSessionInvalidatedAcrossAdminApis() throws Exception {
        Integer adminId = registerStudent("wpc_lock_adm", "Locked Admin", "AdminPass123");
        String email = emailOf(adminId);
        try {
            jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", adminId);
            MockHttpSession adminStatsSession = CsrfTestSupport.loginWithCsrf(mockMvc, email, "AdminPass123");
            MockHttpSession adminWriteSession = CsrfTestSupport.loginWithCsrf(mockMvc, email, "AdminPass123");
            MockHttpSession adminQuestionSession = CsrfTestSupport.loginWithCsrf(mockMvc, email, "AdminPass123");

            mockMvc.perform(get("/api/admin/statistics").session(adminStatsSession)).andExpect(status().isOk());
            mockMvc.perform(get("/api/questions/1").session(adminQuestionSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctAnswer").value("A"));

            int examsBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exams", Integer.class);

            // Khóa Admin trong DB
            jdbcTemplate.update("UPDATE users SET is_active = FALSE WHERE id = ?", adminId);
            assertEquals(Boolean.FALSE, jdbcTemplate.queryForObject(
                    "SELECT is_active FROM users WHERE id = ?", Boolean.class, adminId));

            // 1. /api/admin/statistics bị chặn 401 & session bị invalidate
            mockMvc.perform(get("/api/admin/statistics").session(adminStatsSession))
                    .andExpect(status().isUnauthorized());
            assertTrue(adminStatsSession.isInvalid());
            mockMvc.perform(get("/api/users").session(adminStatsSession))
                    .andExpect(status().isForbidden());

            // 2. Tạo đề thi qua /api/exams bị chặn & DB không phát sinh đề mới
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminWriteSession, post("/api/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Blocked Admin Exam\",\"description\":\"x\",\"durationMinutes\":60}"))
                    .andExpect(status().isUnauthorized());
            assertTrue(adminWriteSession.isInvalid());
            assertEquals(examsBefore, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exams", Integer.class));

            // 3. GET /api/questions/1 không còn trả Admin DTO (ẩn correctAnswer) & invalidate session
            mockMvc.perform(get("/api/questions/1").session(adminQuestionSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctAnswer").doesNotExist());
            assertTrue(adminQuestionSession.isInvalid());
        } finally {
            cleanupUserById(adminId);
        }
    }

    @Test
    @DisplayName("WPC-03: Hạ quyền ADMIN->STUDENT hoặc nâng STUDENT->ADMIN làm mất hiệu lực Session cũ")
    void testRoleChangedSessionInvalidatedAndEnforcesDbRole() throws Exception {
        Integer tempAdminId = registerStudent("wpc_demote", "Demoted Admin", "RolePass123");
        String adminEmail = emailOf(tempAdminId);
        Integer tempStudentId = registerStudent("wpc_promote", "Promoted Student", "RolePass123");
        String studentEmail = emailOf(tempStudentId);
        try {
            jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", tempAdminId);

            MockHttpSession adminSession1 = CsrfTestSupport.loginWithCsrf(mockMvc, adminEmail, "RolePass123");
            MockHttpSession adminSession2 = CsrfTestSupport.loginWithCsrf(mockMvc, adminEmail, "RolePass123");
            MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, studentEmail, "RolePass123");

            // Hạ quyền Admin -> STUDENT trong DB
            jdbcTemplate.update("UPDATE users SET role = 'STUDENT' WHERE id = ?", tempAdminId);
            assertEquals("STUDENT", jdbcTemplate.queryForObject(
                    "SELECT role FROM users WHERE id = ?", String.class, tempAdminId));

            // 1. Session cũ gọi Admin API -> 403 & bị invalidate
            mockMvc.perform(get("/api/admin/statistics").session(adminSession1))
                    .andExpect(status().isForbidden());
            assertTrue(adminSession1.isInvalid());
            mockMvc.perform(get("/api/auth/me").session(adminSession1))
                    .andExpect(status().isUnauthorized());

            // 2. Session cũ gọi GET /api/questions/1 -> mất quyền Admin (ẩn correctAnswer) & bị invalidate
            mockMvc.perform(get("/api/questions/1").session(adminSession2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctAnswer").doesNotExist());
            assertTrue(adminSession2.isInvalid());

            // 3. Nâng quyền STUDENT -> ADMIN trong DB: session STUDENT cũ không tự hưởng quyền ADMIN mà bị thu hồi
            jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", tempStudentId);
            mockMvc.perform(get("/api/admin/statistics").session(studentSession))
                    .andExpect(status().isForbidden());
            assertTrue(studentSession.isInvalid());

            // Đăng nhập lại bằng phiên mới nhận đúng quyền ADMIN từ DB
            MockHttpSession freshPromotedAdmin = CsrfTestSupport.loginWithCsrf(mockMvc, studentEmail, "RolePass123");
            mockMvc.perform(get("/api/admin/statistics").session(freshPromotedAdmin))
                    .andExpect(status().isOk());

            // 4. Student hoạt động bình thường gọi API Admin vẫn bị 403 nhưng KHÔNG bị hủy session hợp lệ
            MockHttpSession normalStudent = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
            mockMvc.perform(get("/api/admin/statistics").session(normalStudent))
                    .andExpect(status().isForbidden());
            assertFalse(normalStudent.isInvalid());
            mockMvc.perform(get("/api/history").session(normalStudent))
                    .andExpect(status().isOk());
        } finally {
            cleanupUserById(tempAdminId);
            cleanupUserById(tempStudentId);
        }
    }

    @Test
    @DisplayName("WPC-04: Chặn IDOR giữa 2 Student trên History, Exam Results và Profile/ChangePassword (cả HTTP & DB)")
    void testCrossStudentIdorOnHistoryExamResultsAndProfile() throws Exception {
        Integer studentAId = registerStudent("wpc_idor_a", "Student Alpha", "AlphaPass1");
        String emailA = emailOf(studentAId);
        Integer studentBId = registerStudent("wpc_idor_b", "Student Beta", "BetaPass123");
        String emailB = emailOf(studentBId);
        try {
            MockHttpSession sessionA = CsrfTestSupport.loginWithCsrf(mockMvc, emailA, "AlphaPass1");
            MockHttpSession sessionB = CsrfTestSupport.loginWithCsrf(mockMvc, emailB, "BetaPass123");

            // Student A nộp 1 bài
            MvcResult resA = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionA, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":1,\"answers\":{\"1\":\"A\",\"2\":\"C\"}}"))
                    .andExpect(status().isOk())
                    .andReturn();
            Integer resultAId = ((Number) JsonPath.read(resA.getResponse().getContentAsString(), "$.resultId")).intValue();

            int aResultsBefore = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentAId);
            int bResultsBefore = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentBId);
            String aOriginalHash = jdbcTemplate.queryForObject(
                    "SELECT password FROM users WHERE id = ?", String.class, studentAId);

            // 1. History & Exam Result IDOR
            mockMvc.perform(get("/api/history").session(sessionB).param("userId", String.valueOf(studentAId)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/history").session(sessionB))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").value(studentBId))
                    .andExpect(jsonPath("$.total").value(0));
            mockMvc.perform(get("/api/history/" + resultAId).session(sessionB))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/history/" + resultAId + "/details").session(sessionB))
                    .andExpect(status().isForbidden());

            // 2. Exam Submit mạo danh userId của Student A
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":1,\"userId\":" + studentAId + ",\"answers\":{\"1\":\"A\",\"2\":\"A\"}}"))
                    .andExpect(status().isForbidden());
            assertEquals(aResultsBefore, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentAId));
            assertEquals(bResultsBefore, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentBId));

            // 3. Profile & Change Password IDOR
            mockMvc.perform(get("/api/auth/profile").session(sessionB).param("userId", String.valueOf(studentAId)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, put("/api/auth/profile"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"userId\":" + studentAId + ",\"fullName\":\"Hacked Alpha\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, put("/api/auth/profile"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"id\":" + studentAId + ",\"fullName\":\"Hacked Alpha 2\"}"))
                    .andExpect(status().isForbidden());
            assertEquals("Student Alpha", jdbcTemplate.queryForObject(
                    "SELECT full_name FROM users WHERE id = ?", String.class, studentAId));

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, post("/api/auth/change-password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"userId":%d,"currentPassword":"BetaPass123","newPassword":"HackedPassword1","confirmPassword":"HackedPassword1"}
                                    """.formatted(studentAId)))
                    .andExpect(status().isForbidden());
            assertEquals(aOriginalHash, jdbcTemplate.queryForObject(
                    "SELECT password FROM users WHERE id = ?", String.class, studentAId));
        } finally {
            cleanupUserById(studentAId);
            cleanupUserById(studentBId);
        }
    }

    @Test
    @DisplayName("WPC-05: Chặn IDOR giữa 2 Student trên Exam Draft, Writing Draft, Speaking Upload, Recording Media và Submit Speaking URL")
    void testCrossStudentIdorOnDraftsSpeakingWritingAndMedia() throws Exception {
        Integer studentAId = registerStudent("wpc_sw_a", "SW Student A", "SwPass1234");
        String emailA = emailOf(studentAId);
        Integer studentBId = registerStudent("wpc_sw_b", "SW Student B", "SwPass1234");
        String emailB = emailOf(studentBId);
        Integer tempAdminId = registerStudent("wpc_sw_adm", "SW Temp Admin", "SwPass1234");
        String adminEmail = emailOf(tempAdminId);

        String suffix = String.valueOf(System.nanoTime());
        String examCode = "WPC_SW_EXAM_" + suffix;
        String spkCode = "WPC_SPK_" + suffix;
        String wrtCode = "WPC_WRT_" + suffix;

        Integer swExamId = null;
        Integer spkQid = null;
        Integer wrtQid = null;
        Path uploadedFile = null;

        try {
            jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", tempAdminId);

            jdbcTemplate.update(
                    "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, 30, TRUE, 1, ?)",
                    "WPC SW Exam", "Temp exam for WPC-05", examCode);
            swExamId = jdbcTemplate.queryForObject("SELECT id FROM exams WHERE exam_code = ?", Integer.class, examCode);

            jdbcTemplate.update(
                    "INSERT INTO questions (content, part, part_id, question_type, question_code, sample_answer, rubric) VALUES (?, 'Speaking', 8, 'SPEAKING', ?, 'Sample', 'Rubric')",
                    "Describe the photo.", spkCode);
            spkQid = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE question_code = ?", Integer.class, spkCode);

            jdbcTemplate.update(
                    "INSERT INTO questions (content, part, part_id, question_type, question_code, sample_answer, rubric) VALUES (?, 'Writing', 9, 'WRITING', ?, 'Sample', 'Rubric')",
                    "Write an email reply.", wrtCode);
            wrtQid = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE question_code = ?", Integer.class, wrtCode);

            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", swExamId, spkQid);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 2)", swExamId, wrtQid);

            MockHttpSession sessionA = CsrfTestSupport.loginWithCsrf(mockMvc, emailA, "SwPass1234");
            MockHttpSession sessionB = CsrfTestSupport.loginWithCsrf(mockMvc, emailB, "SwPass1234");
            MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
            MockHttpSession demotedAdminSession = CsrfTestSupport.loginWithCsrf(mockMvc, adminEmail, "SwPass1234");

            // 1. Student A tạo Speaking Recording, Writing Draft, Exam Draft
            byte[] audioBytes = new byte[96];
            Arrays.fill(audioBytes, (byte) 0x2B);
            MockMultipartFile spkFile = new MockMultipartFile("file", "a-rec.webm", "audio/webm", audioBytes);
            String csrfA = CsrfTestSupport.fetchToken(mockMvc, sessionA);

            MvcResult uploadRes = mockMvc.perform(multipart("/api/exam/speaking/upload-recording")
                            .file(spkFile)
                            .param("examId", String.valueOf(swExamId))
                            .param("questionId", String.valueOf(spkQid))
                            .param("attemptKey", "att_a")
                            .param("durationSeconds", "15")
                            .session(sessionA)
                            .header(CsrfTestSupport.CSRF_HEADER, csrfA))
                    .andExpect(status().isOk())
                    .andReturn();
            String audioUrl = JsonPath.read(uploadRes.getResponse().getContentAsString(), "$.audioUrl");
            String storageFile = audioUrl.substring("/api/media/recordings/".length());
            uploadedFile = Paths.get(uploadDir, "speaking-recordings", storageFile).toAbsolutePath().normalize();

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionA, post("/api/exam/writing/save-draft"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"questionId":%d,"attemptKey":"wrt_a","responseText":"Original essay by A"}
                                    """.formatted(swExamId, wrtQid)))
                    .andExpect(status().isOk());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionA, put("/api/exam/" + swExamId + "/draft"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"draftKey\":\"SW_KEY_SHARED\",\"answers\":{},\"currentIndex\":1}"))
                    .andExpect(status().isOk());

            // 2. Student B bị chặn IDOR trên Exam Drafts
            mockMvc.perform(get("/api/exam/" + swExamId + "/draft")
                            .session(sessionB)
                            .param("draftKey", "SW_KEY_SHARED")
                            .param("userId", String.valueOf(studentAId)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/exam/" + swExamId + "/draft")
                            .session(sessionB)
                            .param("draftKey", "SW_KEY_SHARED"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.found").value(false));
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, put("/api/exam/" + swExamId + "/draft"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"userId":%d,"draftKey":"SW_KEY_SHARED","currentIndex":99}
                                    """.formatted(studentAId)))
                    .andExpect(status().isForbidden());
            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT current_index FROM exam_drafts WHERE user_id = ? AND exam_id = ? AND draft_key = 'SW_KEY_SHARED'",
                    Integer.class, studentAId, swExamId));

            // 3. Student B bị chặn IDOR trên Writing Submissions
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, post("/api/exam/writing/save-draft"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"userId":%d,"examId":%d,"questionId":%d,"attemptKey":"wrt_a","responseText":"Overwritten by B"}
                                    """.formatted(studentAId, swExamId, wrtQid)))
                    .andExpect(status().isForbidden());
            assertEquals("Original essay by A", jdbcTemplate.queryForObject(
                    "SELECT response_text FROM writing_submissions WHERE user_id = ? AND exam_id = ? AND question_id = ?",
                    String.class, studentAId, swExamId, wrtQid));

            // 4. Student B bị chặn IDOR khi upload Speaking hộ A & khi gắn audioUrl của A vào bài nộp của B
            String csrfB = CsrfTestSupport.fetchToken(mockMvc, sessionB);
            mockMvc.perform(multipart("/api/exam/speaking/upload-recording")
                            .file(new MockMultipartFile("file", "spoof.webm", "audio/webm", audioBytes))
                            .param("examId", String.valueOf(swExamId))
                            .param("questionId", String.valueOf(spkQid))
                            .param("userId", String.valueOf(studentAId))
                            .session(sessionB)
                            .header(CsrfTestSupport.CSRF_HEADER, csrfB))
                    .andExpect(status().isForbidden());
            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM speaking_submissions WHERE exam_id = ?", Integer.class, swExamId));

            int bResultsBefore = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentBId);
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionB, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"skill":"SPEAKING","speakingResponses":{"%d":{"audioUrl":"%s","durationSeconds":15}}}
                                    """.formatted(swExamId, spkQid, audioUrl)))
                    .andExpect(status().isForbidden());
            assertEquals(bResultsBefore, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, studentBId));

            // 5. Recording Media endpoint: B bị 403, Admin hoạt động được 200, Admin bị hạ quyền bị 401, Student A bị khóa bị 401
            mockMvc.perform(get(audioUrl)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(audioUrl).session(sessionB)).andExpect(status().isForbidden());
            mockMvc.perform(get(audioUrl).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(audioBytes));

            jdbcTemplate.update("UPDATE users SET role = 'STUDENT' WHERE id = ?", tempAdminId);
            mockMvc.perform(get(audioUrl).session(demotedAdminSession)).andExpect(status().isUnauthorized());
            assertTrue(demotedAdminSession.isInvalid());

            mockMvc.perform(get(audioUrl).session(sessionA))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(audioBytes));

            jdbcTemplate.update("UPDATE users SET is_active = FALSE WHERE id = ?", studentAId);
            mockMvc.perform(get(audioUrl).session(sessionA)).andExpect(status().isUnauthorized());
            assertTrue(sessionA.isInvalid());
        } finally {
            if (uploadedFile != null) {
                Files.deleteIfExists(uploadedFile);
            }
            cleanupExamAndQuestions(swExamId, spkQid != null && wrtQid != null ? List.of(spkQid, wrtQid) : null);
            cleanupUserById(studentAId);
            cleanupUserById(studentBId);
            cleanupUserById(tempAdminId);
        }
    }
}
