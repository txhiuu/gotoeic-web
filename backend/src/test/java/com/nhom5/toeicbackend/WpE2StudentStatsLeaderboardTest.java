package com.nhom5.toeicbackend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử WP-E2 – Student Statistics & Leaderboard:
 * - STATS-01..07: Auth, Isolation, Submitted Filter, MCQ Calculation, Skill Split, Part Analysis & Period Filter
 * - LEADERBOARD-01..04: Eligibility, Ranking Integrity & Tie-breakers, Privacy & Empty State
 */
@SpringBootTest
@AutoConfigureMockMvc
class WpE2StudentStatsLeaderboardTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ZoneId STATS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final Set<String> FORBIDDEN_LEADERBOARD_KEYS = Set.of(
            "email",
            "phone",
            "phoneNumber",
            "password",
            "passwordHash",
            "matKhau",
            "resetToken",
            "reset_token",
            "userId",
            "user_id",
            "role"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    private MockHttpSession loginUser(int userId, String password) throws Exception {
        String email = jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
        return CsrfTestSupport.loginWithCsrf(mockMvc, email, password);
    }

    private int createExam(int createdBy, String title) {
        jdbcTemplate.update(
                "INSERT INTO exams (title, description, duration_minutes, is_public, created_by) VALUES (?, ?, ?, TRUE, ?)",
                title, "WP-E2 Fixture Exam", 120, createdBy
        );
        Integer id = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE title = ? ORDER BY id DESC LIMIT 1",
                Integer.class, title
        );
        assertNotNull(id);
        return id;
    }

    private int createQuestion(int examId, int orderIndex, String content, String partCode, int partId, String qType) {
        jdbcTemplate.update(
                "INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type) "
                        + "VALUES (?, 'Opt A', 'Opt B', 'Opt C', 'Opt D', 'A', 'Giai thich WP-E2', ?, ?, ?)",
                content, partCode, partId, qType
        );
        Integer qId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM questions", Integer.class);
        assertNotNull(qId);
        jdbcTemplate.update(
                "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)",
                examId, qId, orderIndex
        );
        return qId;
    }

    private int insertExamResult(
            int userId,
            int examId,
            double score,
            int totalCorrect,
            int totalQuestions,
            String examType,
            String status,
            String sectionMode,
            String skill,
            Integer correctL,
            Integer totalL,
            Integer correctR,
            Integer totalR,
            Integer toeicL,
            Integer toeicR,
            Timestamp submittedAt) {
        jdbcTemplate.update(
                "INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, submitted_at, "
                        + "exam_type, status, section_mode, skill, correct_listening, total_listening, "
                        + "correct_reading, total_reading, listening_toeic_score, reading_toeic_score) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                userId, examId, score, totalCorrect, totalQuestions, submittedAt,
                examType, status, sectionMode, skill,
                correctL, totalL, correctR, totalR, toeicL, toeicR
        );
        Integer id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM exam_results WHERE user_id = ?", Integer.class, userId);
        assertNotNull(id);
        return id;
    }

    private void insertDetail(
            int resultId,
            int questionId,
            String selectedOption,
            Integer isCorrect,
            String questionType,
            String gradingStatus,
            String responseText,
            String audioUrl) {
        jdbcTemplate.update(
                "INSERT INTO user_exam_details (selected_option, is_correct, questions_id, user_exam_id, is_flagged, "
                        + "response_text, audio_response_url, question_type, grading_status) "
                        + "VALUES (?, ?, ?, ?, FALSE, ?, ?, ?, ?)",
                selectedOption, isCorrect, questionId, resultId, responseText, audioUrl, questionType, gradingStatus
        );
    }

    private void cleanupUser(Integer userId) {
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
                jdbcTemplate.update("DELETE FROM user_exam_details WHERE questions_id = ?", qid);
                jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
            }
        }
    }

    private Timestamp nowVn() {
        return Timestamp.from(ZonedDateTime.now(STATS_ZONE).minusMinutes(5).toInstant());
    }

    private Timestamp daysAgoVn(int days) {
        return Timestamp.from(LocalDate.now(STATS_ZONE).minusDays(days).atTime(14, 0).atZone(STATS_ZONE).toInstant());
    }

    private void assertNoForbiddenKeys(JsonNode node, String path) {
        if (node == null) return;
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> entry : node.properties()) {
                String key = entry.getKey();
                assertFalse(
                        FORBIDDEN_LEADERBOARD_KEYS.contains(key),
                        "Không được trả trường nhạy cảm '" + key + "' tại " + path
                );
                assertNoForbiddenKeys(entry.getValue(), path + "." + key);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                assertNoForbiddenKeys(node.get(i), path + "[" + i + "]");
            }
        }
    }

    @Test
    @DisplayName("STATS-01 – Session Authentication & Active User Validation")
    void stats01SessionAuthentication() throws Exception {
        // Guest bị từ chối 401
        mockMvc.perform(get("/api/stats/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", not(emptyOrNullString())));

        Integer studentId = null;
        try {
            studentId = registerStudent("stats01", "Nguyen Van Stats01", "StudentPass1");
            MockHttpSession session = loginUser(studentId, "StudentPass1");

            // Student hợp lệ gọi thành công (lấy user từ Session, chưa có bài nộp -> số liệu 0)
            mockMvc.perform(get("/api/stats/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.period").value("all"))
                    .andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh"))
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(0))
                    .andExpect(jsonPath("$.parts", hasSize(0)))
                    .andExpect(jsonPath("$.trends", hasSize(0)));

            // Khóa tài khoản trong DB -> phiên cũ lập tức bị từ chối 401 (tương thích WP-C)
            jdbcTemplate.update("UPDATE users SET is_active = FALSE WHERE id = ?", studentId);
            mockMvc.perform(get("/api/stats/me").session(session))
                    .andExpect(status().isUnauthorized());
        } finally {
            cleanupUser(studentId);
        }
    }

    @Test
    @DisplayName("STATS-02 – User Isolation (không cho phép xem thống kê của người khác)")
    void stats02UserIsolation() throws Exception {
        Integer studentA = null;
        Integer studentB = null;
        Integer examA = null;
        Integer examB = null;
        List<Integer> createdQids = new ArrayList<>();
        try {
            studentA = registerStudent("stats02_a", "Student Isolation A", "StudentPass1");
            studentB = registerStudent("stats02_b", "Student Isolation B", "StudentPass1");
            examA = createExam(1, "WP-E2 Isolation Exam A " + System.nanoTime());
            examB = createExam(1, "WP-E2 Isolation Exam B " + System.nanoTime());

            int qA = createQuestion(examA, 1, "Iso Q A " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qB = createQuestion(examB, 1, "Iso Q B " + System.nanoTime(), "Part 5", 5, "MCQ");
            createdQids.addAll(List.of(qA, qB));

            int resA = insertExamResult(studentA, examA, 10.0, 1, 1, "MOCK", "SUBMITTED", "FULL_TEST",
                    "READING", null, null, 1, 1, null, 495, nowVn());
            insertDetail(resA, qA, "A", 1, "MCQ", "GRADED", null, null);

            int resB1 = insertExamResult(studentB, examB, 5.0, 1, 2, "MOCK", "SUBMITTED", "FULL_TEST",
                    "READING", null, null, 1, 2, null, 250, nowVn());
            insertDetail(resB1, qB, "A", 1, "MCQ", "GRADED", null, null);
            int resB2 = insertExamResult(studentB, examB, 10.0, 1, 1, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "READING", null, null, 1, 1, null, null, nowVn());
            insertDetail(resB2, qB, "A", 1, "MCQ", "GRADED", null, null);

            MockHttpSession sessionA = loginUser(studentA, "StudentPass1");

            // Truyền query ?userId=studentB bị chặn 403
            mockMvc.perform(get("/api/stats/me").param("userId", String.valueOf(studentB)).session(sessionA))
                    .andExpect(status().isForbidden());

            // Truyền query lạ ?studentId=studentB bị bỏ qua, chỉ trả về đúng dữ liệu của Student A
            mockMvc.perform(get("/api/stats/me").param("studentId", String.valueOf(studentB)).session(sessionA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(1))
                    .andExpect(jsonPath("$.overview.totalMcqQuestions").value(1))
                    .andExpect(jsonPath("$.overview.totalMcqCorrect").value(1))
                    .andExpect(jsonPath("$.recentAttempts", hasSize(1)))
                    .andExpect(jsonPath("$.recentAttempts[0].examId").value(examA));
        } finally {
            cleanupUser(studentA);
            cleanupUser(studentB);
            cleanupExamAndQuestions(examA, createdQids);
            cleanupExamAndQuestions(examB, List.of());
        }
    }

    @Test
    @DisplayName("STATS-03 – Submitted Filter (bỏ qua IN_PROGRESS, draft & không đếm trùng submissionId)")
    void stats03SubmittedFilterAndNoDuplicateCount() throws Exception {
        Integer studentId = null;
        Integer examId = null;
        List<Integer> qids = new ArrayList<>();
        try {
            studentId = registerStudent("stats03", "Student Filter 03", "StudentPass1");
            examId = createExam(1, "WP-E2 Submit Filter Exam " + System.nanoTime());
            int q1 = createQuestion(examId, 1, "Submit Filter Q1 " + System.nanoTime(), "Part 5", 5, "MCQ");
            qids.add(q1);

            MockHttpSession session = loginUser(studentId, "StudentPass1");
            String subId = "wpe2-sub-" + System.nanoTime();
            String submitPayload = """
                    {"examId":%d,"sectionMode":"FULL_TEST","submissionId":"%s","answers":{"%d":"A"}}
                    """.formatted(examId, subId, q1);

            // Nộp lần 1
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(submitPayload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Nộp lại cùng submissionId (idempotent replay) -> không tạo bản ghi thứ 2
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(submitPayload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.duplicateIgnored").value(true));

            // Thêm bản ghi IN_PROGRESS và draft vào DB -> tuyệt đối không được tính
            int inProgId = insertExamResult(studentId, examId, 0.0, 0, 1, "MOCK", "IN_PROGRESS", "FULL_TEST",
                    "READING", null, null, null, null, null, null, nowVn());
            insertDetail(inProgId, q1, "B", 0, "MCQ", "GRADED", null, null);
            jdbcTemplate.update(
                    "INSERT INTO exam_drafts (user_id, exam_id, draft_key, section_mode, answers_json) VALUES (?, ?, ?, 'FULL_TEST', '{}')",
                    studentId, examId, "draft-" + System.nanoTime()
            );

            mockMvc.perform(get("/api/stats/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(1))
                    .andExpect(jsonPath("$.overview.totalMcqQuestions").value(1))
                    .andExpect(jsonPath("$.overview.totalMcqCorrect").value(1));
        } finally {
            cleanupUser(studentId);
            cleanupExamAndQuestions(examId, qids);
        }
    }

    @Test
    @DisplayName("STATS-04 – MCQ Calculation (loại trừ is_correct IS NULL và Speaking/Writing)")
    void stats04McqCalculationExcludesNullAndSw() throws Exception {
        Integer studentId = null;
        Integer examId = null;
        List<Integer> qids = new ArrayList<>();
        try {
            studentId = registerStudent("stats04", "Student MCQ 04", "StudentPass1");
            examId = createExam(1, "WP-E2 Mixed MCQ & SW " + System.nanoTime());

            int qMcq1 = createQuestion(examId, 1, "MCQ 1 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qMcq2 = createQuestion(examId, 2, "MCQ 2 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qMcq3 = createQuestion(examId, 3, "MCQ 3 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qMcq4 = createQuestion(examId, 4, "MCQ 4 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qNullMcq = createQuestion(examId, 5, "Null MCQ " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qSpk1 = createQuestion(examId, 6, "Speaking 1 " + System.nanoTime(), "Speaking", 8, "SPEAKING");
            int qSpk2 = createQuestion(examId, 7, "Speaking 2 " + System.nanoTime(), "Speaking", 8, "SPEAKING");
            int qWrt1 = createQuestion(examId, 8, "Writing 1 " + System.nanoTime(), "Writing", 9, "WRITING");
            qids.addAll(List.of(qMcq1, qMcq2, qMcq3, qMcq4, qNullMcq, qSpk1, qSpk2, qWrt1));

            // 1 bài trộn gồm 4 MCQ (3 đúng, 1 sai) + 1 câu is_correct NULL + 1 Writing
            int mixedId = insertExamResult(studentId, examId, 7.5, 3, 6, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", null, null, 3, 4, null, 371, nowVn());
            insertDetail(mixedId, qMcq1, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(mixedId, qMcq2, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(mixedId, qMcq3, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(mixedId, qMcq4, "B", 0, "MCQ", "GRADED", null, null);
            insertDetail(mixedId, qNullMcq, "A", null, "MCQ", "PENDING_REVIEW", null, null);
            insertDetail(mixedId, qWrt1, "", null, "WRITING", "PENDING_REVIEW", "Essay content here", null);

            // 1 bài thuần Speaking (score = 0.0 trong DB) -> không được kéo tụt averageMcqScore10
            int swId = insertExamResult(studentId, examId, 0.0, 0, 2, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "SPEAKING", null, null, null, null, null, null, nowVn());
            insertDetail(swId, qSpk1, "", null, "SPEAKING", "PENDING_REVIEW", null, "/uploads/sp1.webm");
            insertDetail(swId, qSpk2, "", null, "SPEAKING", "UNANSWERED", null, null);

            MockHttpSession session = loginUser(studentId, "StudentPass1");

            mockMvc.perform(get("/api/stats/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(2))
                    .andExpect(jsonPath("$.overview.mcqAttemptsCount").value(1))
                    .andExpect(jsonPath("$.overview.totalMcqQuestions").value(4))
                    .andExpect(jsonPath("$.overview.totalMcqCorrect").value(3))
                    .andExpect(jsonPath("$.overview.mcqAccuracyPercent").value(75.0))
                    .andExpect(jsonPath("$.overview.averageMcqScore10").value(7.5))
                    .andExpect(jsonPath("$.speakingWriting.speakingAttemptsCount").value(1))
                    .andExpect(jsonPath("$.speakingWriting.writingAttemptsCount").value(1))
                    .andExpect(jsonPath("$.speakingWriting.speakingTasksTotal").value(2))
                    .andExpect(jsonPath("$.speakingWriting.speakingTasksCompleted").value(1))
                    .andExpect(jsonPath("$.speakingWriting.writingTasksTotal").value(1))
                    .andExpect(jsonPath("$.speakingWriting.writingTasksCompleted").value(1))
                    .andExpect(jsonPath("$.speakingWriting.evaluationMode").value("SELF_EVALUATION"));
        } finally {
            cleanupUser(studentId);
            cleanupExamAndQuestions(examId, qids);
        }
    }

    @Test
    @DisplayName("STATS-05 & STATS-06 – Skill Statistics, Part Breakdown & Weakest Part")
    void stats05And06SkillAndPartAnalysis() throws Exception {
        Integer studentId = null;
        Integer emptyStudentId = null;
        Integer examId = null;
        List<Integer> qids = new ArrayList<>();
        try {
            studentId = registerStudent("stats05", "Student Skills Parts", "StudentPass1");
            emptyStudentId = registerStudent("stats05_empty", "Student Minimal 05", "StudentPass1");
            examId = createExam(1, "WP-E2 Skill & Part Exam " + System.nanoTime());

            // Part 1: 3 câu (3/3 = 100%)
            int qP1_1 = createQuestion(examId, 1, "P1 Q1 " + System.nanoTime(), "Part 1", 1, "MCQ");
            int qP1_2 = createQuestion(examId, 2, "P1 Q2 " + System.nanoTime(), "Part 1", 1, "MCQ");
            int qP1_3 = createQuestion(examId, 3, "P1 Q3 " + System.nanoTime(), "Part 1", 1, "MCQ");
            // Part 2: 2 câu (0/2 = 0%) -> Listening total = 3/5 = 60.0%
            int qP2_1 = createQuestion(examId, 4, "P2 Q1 " + System.nanoTime(), "Part 2", 2, "MCQ");
            int qP2_2 = createQuestion(examId, 5, "P2 Q2 " + System.nanoTime(), "Part 2", 2, "MCQ");
            // Part 5: 4 câu (1/4 = 25%) & Part 7: 2 câu (2/2 = 100%) -> Reading total = 3/6 = 50.0%
            int qP5_1 = createQuestion(examId, 6, "P5 Q1 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qP5_2 = createQuestion(examId, 7, "P5 Q2 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qP5_3 = createQuestion(examId, 8, "P5 Q3 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qP5_4 = createQuestion(examId, 9, "P5 Q4 " + System.nanoTime(), "Part 5", 5, "MCQ");
            int qP7_1 = createQuestion(examId, 10, "P7 Q1 " + System.nanoTime(), "Part 7", 7, "MCQ");
            int qP7_2 = createQuestion(examId, 11, "P7 Q2 " + System.nanoTime(), "Part 7", 7, "MCQ");
            qids.addAll(List.of(qP1_1, qP1_2, qP1_3, qP2_1, qP2_2, qP5_1, qP5_2, qP5_3, qP5_4, qP7_1, qP7_2));

            int resId = insertExamResult(studentId, examId, 5.5, 6, 11, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 3, 5, 3, 6, 295, 250, nowVn());
            insertDetail(resId, qP1_1, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP1_2, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP1_3, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP2_1, "B", 0, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP2_2, "C", 0, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP5_1, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP5_2, "B", 0, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP5_3, "B", 0, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP5_4, "B", 0, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP7_1, "A", 1, "MCQ", "GRADED", null, null);
            insertDetail(resId, qP7_2, "A", 1, "MCQ", "GRADED", null, null);

            // Empty / insufficient sample student: chỉ 1 câu Part 5 sai -> không gán Part yếu giả
            int tinyId = insertExamResult(emptyStudentId, examId, 0.0, 0, 1, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "READING", null, null, 0, 1, null, null, nowVn());
            insertDetail(tinyId, qP5_1, "B", 0, "MCQ", "GRADED", null, null);

            MockHttpSession session = loginUser(studentId, "StudentPass1");
            mockMvc.perform(get("/api/stats/me").session(session))
                    .andExpect(status().isOk())
                    // STATS-05: Tách riêng Listening vs Reading
                    .andExpect(jsonPath("$.listening.answeredQuestions").value(5))
                    .andExpect(jsonPath("$.listening.correctQuestions").value(3))
                    .andExpect(jsonPath("$.listening.accuracyPercent").value(60.0))
                    .andExpect(jsonPath("$.listening.bestToeicScore").value(295))
                    .andExpect(jsonPath("$.reading.answeredQuestions").value(6))
                    .andExpect(jsonPath("$.reading.correctQuestions").value(3))
                    .andExpect(jsonPath("$.reading.accuracyPercent").value(50.0))
                    .andExpect(jsonPath("$.reading.bestToeicScore").value(250))
                    // STATS-06: Part breakdown & weakestPart = Part 2 (0% < 25% Part 5)
                    .andExpect(jsonPath("$.parts", hasSize(4)))
                    .andExpect(jsonPath("$.parts[0].partCode").value("Part 1"))
                    .andExpect(jsonPath("$.parts[0].accuracyPercent").value(100.0))
                    .andExpect(jsonPath("$.parts[1].partCode").value("Part 2"))
                    .andExpect(jsonPath("$.parts[1].accuracyPercent").value(0.0))
                    .andExpect(jsonPath("$.parts[2].partCode").value("Part 5"))
                    .andExpect(jsonPath("$.parts[2].accuracyPercent").value(25.0))
                    .andExpect(jsonPath("$.parts[3].partCode").value("Part 7"))
                    .andExpect(jsonPath("$.parts[3].accuracyPercent").value(100.0))
                    .andExpect(jsonPath("$.weakestPart.partCode").value("Part 2"))
                    .andExpect(jsonPath("$.weakestPart.accuracyPercent").value(0.0));

            MockHttpSession emptySession = loginUser(emptyStudentId, "StudentPass1");
            mockMvc.perform(get("/api/stats/me").session(emptySession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.parts", hasSize(1)))
                    .andExpect(jsonPath("$.weakestPart").value(nullValue()));
        } finally {
            cleanupUser(studentId);
            cleanupUser(emptyStudentId);
            cleanupExamAndQuestions(examId, qids);
        }
    }

    @Test
    @DisplayName("STATS-07 – Period Filter (7d, 30d, all và từ chối giá trị không hợp lệ)")
    void stats07PeriodFilter() throws Exception {
        Integer studentId = null;
        Integer examId = null;
        List<Integer> qids = new ArrayList<>();
        try {
            studentId = registerStudent("stats07", "Student Period 07", "StudentPass1");
            examId = createExam(1, "WP-E2 Period Exam " + System.nanoTime());
            int q1 = createQuestion(examId, 1, "Period Q1 " + System.nanoTime(), "Part 5", 5, "MCQ");
            qids.add(q1);

            int rRecent = insertExamResult(studentId, examId, 10.0, 1, 1, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "READING", null, null, 1, 1, null, null, nowVn());
            insertDetail(rRecent, q1, "A", 1, "MCQ", "GRADED", null, null);

            int r15d = insertExamResult(studentId, examId, 0.0, 0, 1, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "READING", null, null, 0, 1, null, null, daysAgoVn(15));
            insertDetail(r15d, q1, "B", 0, "MCQ", "GRADED", null, null);

            int r45d = insertExamResult(studentId, examId, 10.0, 1, 1, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "READING", null, null, 1, 1, null, null, daysAgoVn(45));
            insertDetail(r45d, q1, "A", 1, "MCQ", "GRADED", null, null);

            MockHttpSession session = loginUser(studentId, "StudentPass1");

            mockMvc.perform(get("/api/stats/me").param("period", "7d").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.period").value("7d"))
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(1))
                    .andExpect(jsonPath("$.overview.mcqAccuracyPercent").value(100.0))
                    .andExpect(jsonPath("$.trends", hasSize(1)));

            mockMvc.perform(get("/api/stats/me").param("period", "30d").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.period").value("30d"))
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(2))
                    .andExpect(jsonPath("$.overview.mcqAccuracyPercent").value(50.0))
                    .andExpect(jsonPath("$.trends", hasSize(2)));

            mockMvc.perform(get("/api/stats/me").param("period", "all").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.period").value("all"))
                    .andExpect(jsonPath("$.overview.totalSubmittedAttempts").value(3))
                    .andExpect(jsonPath("$.trends", hasSize(3)));

            mockMvc.perform(get("/api/stats/me").param("period", "invalid_range").session(session))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("period")));
        } finally {
            cleanupUser(studentId);
            cleanupExamAndQuestions(examId, qids);
        }
    }

    @Test
    @DisplayName("LEADERBOARD-01, 02 & 03 – Eligibility, Ranking Tie-breakers & Zero PII Leakage")
    void leaderboard010203EligibilityRankingPrivacy() throws Exception {
        Integer adminHelper = null;
        Integer lockedStudent = null;
        Integer inProgressStudent = null;
        Integer practiceStudent = null;
        Integer swStudent = null;
        Integer sBest = null;
        Integer sTieEarly = null;
        Integer sTieLate = null;
        Integer sTieAccHigh = null;
        Integer examId = null;

        try {
            adminHelper = registerStudent("lb_admin", "Hidden Admin LB", "StudentPass1");
            jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", adminHelper);

            lockedStudent = registerStudent("lb_locked", "Locked Student LB", "StudentPass1");
            jdbcTemplate.update("UPDATE users SET is_active = FALSE WHERE id = ?", lockedStudent);

            inProgressStudent = registerStudent("lb_inprog", "InProgress Student LB", "StudentPass1");
            practiceStudent = registerStudent("lb_practice", "Practice Student LB", "StudentPass1");
            swStudent = registerStudent("lb_sw", "SW Student LB", "StudentPass1");
            sBest = registerStudent("lb_best", "Top Student Best", "StudentPass1");
            sTieEarly = registerStudent("lb_tie_early", "Tie Student Early", "StudentPass1");
            sTieLate = registerStudent("lb_tie_late", "Tie Student Late", "StudentPass1");
            sTieAccHigh = registerStudent("lb_acc_high", "Tie Student Acc High", "StudentPass1");

            examId = createExam(1, "WP-E2 Leaderboard Mock LR " + System.nanoTime());

            // Admin 990 -> EXCLUDED
            insertExamResult(adminHelper, examId, 10.0, 200, 200, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 100, 100, 100, 100, 495, 495, nowVn());
            // Locked Student 980 -> EXCLUDED
            insertExamResult(lockedStudent, examId, 9.8, 196, 200, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 98, 100, 98, 100, 490, 490, nowVn());
            // IN_PROGRESS 990 -> EXCLUDED
            insertExamResult(inProgressStudent, examId, 10.0, 200, 200, "MOCK", "IN_PROGRESS", "FULL_TEST",
                    "MIXED", 100, 100, 100, 100, 495, 495, nowVn());
            // PRACTICE 990 -> EXCLUDED
            insertExamResult(practiceStudent, examId, 10.0, 20, 20, "PRACTICE", "SUBMITTED", "PRACTICE",
                    "MIXED", 10, 10, 10, 10, 495, 495, nowVn());
            // SPEAKING skill -> EXCLUDED
            insertExamResult(swStudent, examId, 0.0, 0, 5, "MOCK", "SUBMITTED", "FULL_TEST",
                    "SPEAKING", 10, 10, 10, 10, 495, 495, nowVn());

            // Eligible Student sBest: hai lượt thi (920 và 960) -> lấy lượt cao nhất 960 (1 dòng duy nhất)
            insertExamResult(sBest, examId, 9.0, 180, 200, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 92, 100, 88, 100, 470, 450, daysAgoVn(2));
            insertExamResult(sBest, examId, 9.6, 192, 200, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 97, 100, 95, 100, 485, 475, nowVn());

            // Đồng điểm 900: sTieAccHigh (90%) thắng sTieEarly (80%, nộp sớm) thắng sTieLate (80%, nộp muộn hơn)
            insertExamResult(sTieAccHigh, examId, 9.0, 90, 100, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 45, 50, 45, 50, 450, 450, nowVn());
            insertExamResult(sTieEarly, examId, 8.0, 80, 100, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 40, 50, 40, 50, 450, 450, daysAgoVn(5));
            insertExamResult(sTieLate, examId, 8.0, 80, 100, "MOCK", "SUBMITTED", "FULL_TEST",
                    "MIXED", 40, 50, 40, 50, 450, 450, daysAgoVn(1));

            // Validate tham số limit sai
            mockMvc.perform(get("/api/leaderboard").param("limit", "0"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(get("/api/leaderboard").param("limit", "51"))
                    .andExpect(status().isBadRequest());

            // Guest truy cập hợp lệ & không lộ PII
            MvcResult guestRes = mockMvc.perform(get("/api/leaderboard").param("limit", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rankingPolicy").value("MOCK_FULL_TEST_LR_TOEIC"))
                    .andExpect(jsonPath("$.entries[*].displayName", hasItems(
                            "Top Student Best", "Tie Student Acc High", "Tie Student Early", "Tie Student Late")))
                    .andExpect(jsonPath("$.entries[*].displayName", not(hasItem("Hidden Admin LB"))))
                    .andExpect(jsonPath("$.entries[*].displayName", not(hasItem("Locked Student LB"))))
                    .andExpect(jsonPath("$.entries[*].displayName", not(hasItem("InProgress Student LB"))))
                    .andExpect(jsonPath("$.entries[*].displayName", not(hasItem("Practice Student LB"))))
                    .andExpect(jsonPath("$.entries[*].displayName", not(hasItem("SW Student LB"))))
                    .andReturn();

            String guestJson = guestRes.getResponse().getContentAsString();
            JsonNode root = MAPPER.readTree(guestJson);
            assertNoForbiddenKeys(root, "$");
            assertFalse(guestJson.contains("@gmail.com"), "Email của học viên tuyệt đối không được xuất hiện trong leaderboard");

            List<String> names = JsonPath.read(guestJson, "$.entries[*].displayName");
            int idxBest = names.indexOf("Top Student Best");
            int idxAccHigh = names.indexOf("Tie Student Acc High");
            int idxTieEarly = names.indexOf("Tie Student Early");
            int idxTieLate = names.indexOf("Tie Student Late");
            assertTrue(idxBest < idxAccHigh && idxAccHigh < idxTieEarly && idxTieEarly < idxTieLate,
                    "Thứ tự xếp hạng & quy tắc đồng điểm phải đúng: " + names);
            assertEquals(1, Collections.frequency(names, "Top Student Best"), "Mỗi học viên chỉ xuất hiện 1 lần với thành tích tốt nhất");

            // Khi sTieEarly đăng nhập gọi leaderboard -> đánh dấu currentUser = true cho đúng bản ghi của mình
            MockHttpSession earlySession = loginUser(sTieEarly, "StudentPass1");
            mockMvc.perform(get("/api/leaderboard").session(earlySession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entries[" + idxTieEarly + "].currentUser").value(true))
                    .andExpect(jsonPath("$.entries[" + idxBest + "].currentUser").value(false));
        } finally {
            cleanupUser(adminHelper);
            cleanupUser(lockedStudent);
            cleanupUser(inProgressStudent);
            cleanupUser(practiceStudent);
            cleanupUser(swStudent);
            cleanupUser(sBest);
            cleanupUser(sTieEarly);
            cleanupUser(sTieLate);
            cleanupUser(sTieAccHigh);
            cleanupExamAndQuestions(examId, List.of());
        }
    }

    @Test
    @Transactional
    @DisplayName("LEADERBOARD-04 – Empty State (không có dữ liệu vẫn trả 200 & mảng rỗng)")
    void leaderboard04EmptyState() throws Exception {
        // Xóa tạm trong scope @Transactional để kiểm chứng trạng thái bảng xếp hạng trống (tự rollback sau test)
        jdbcTemplate.update("DELETE FROM exam_results WHERE listening_toeic_score IS NOT NULL AND reading_toeic_score IS NOT NULL");

        mockMvc.perform(get("/api/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRankedStudents").value(0))
                .andExpect(jsonPath("$.entries", hasSize(0)));
    }
}
