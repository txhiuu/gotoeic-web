package com.nhom5.toeicbackend;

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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử bảo mật WP-B (SEC-01 -> SEC-05):
 * Đảm bảo client không thể tự ghi điểm giả hoặc thao túng kết quả vào Database.
 */
@SpringBootTest
@AutoConfigureMockMvc
class WpBSecureSubmissionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession loginStudent() throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
    }

    private int countExamResults(int userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, userId);
        return count != null ? count : 0;
    }

    private void deleteExamAndQuestions(Integer examId, List<Integer> questionIds) {
        if (examId != null) {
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
    @DisplayName("SEC-01: Chặn POST /api/history và bỏ qua mọi score/totalCorrect giả trên POST /api/exam/submit")
    void testSec01_BlockForgedClientScoreOnHistoryAndSubmit() throws Exception {
        MockHttpSession session = loginStudent();
        int resultsBefore = countExamResults(2);

        // 1. Gọi POST /api/history với CSRF hợp lệ và payload điểm giả -> 405 Method Not Allowed, không tạo dòng DB
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/history"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId": 2, "examId": 1, "totalCorrect": 2, "totalQuestions": 2, "score": 10.0}
                                """))
                .andExpect(status().isMethodNotAllowed());
        assertEquals(resultsBefore, countExamResults(2), "POST /api/history tuyệt đối không được ghi vào exam_results");

        // 2. Gọi POST /api/history thiếu CSRF -> 403 Forbidden, không tạo dòng DB
        mockMvc.perform(post("/api/history")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 2, \"examId\": 1, \"score\": 10.0}"))
                .andExpect(status().isForbidden());
        assertEquals(resultsBefore, countExamResults(2));

        // 3. Gửi kèm score/totalCorrect/scoreToeic giả lên POST /api/exam/submit với toàn bộ đáp án sai (C, D)
        MvcResult submitRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "examId": 1,
                                  "answers": {"1": "C", "2": "D"},
                                  "score": 10.0,
                                  "totalCorrect": 2,
                                  "totalQuestions": 2,
                                  "scoreToeic": 990,
                                  "listeningToeicScore": 495,
                                  "readingToeicScore": 495
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.score").value(0.0))
                .andExpect(jsonPath("$.scoreToeic").value(0))
                .andExpect(jsonPath("$.totalCorrect").value(0))
                .andExpect(jsonPath("$.totalQuestions").value(2))
                .andExpect(jsonPath("$.gradingSummary.listeningToeicScore").value(0))
                .andExpect(jsonPath("$.gradingSummary.readingToeicScore").value(0))
                .andReturn();

        Integer resultId = ((Number) JsonPath.read(submitRes.getResponse().getContentAsString(), "$.resultId")).intValue();
        try {
            assertEquals(resultsBefore + 1, countExamResults(2));
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT score, total_correct, total_questions FROM exam_results WHERE id = ?", resultId);
            assertEquals(0.0, ((Number) row.get("score")).doubleValue(), 0.001);
            assertEquals(0, ((Number) row.get("total_correct")).intValue());
            assertEquals(2, ((Number) row.get("total_questions")).intValue());
        } finally {
            jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", resultId);
        }
    }

    @Test
    @DisplayName("SEC-02: Nộp bài MCQ và Speaking/Writing qua POST /api/exam/submit chấm đúng từ DB")
    void testSec02_NormalSubmitAndOpenEndedGrading() throws Exception {
        MockHttpSession session = loginStudent();

        // Phần A: Nộp MCQ chuẩn qua alias /api/nopbai/nopBai -> đúng 1/2 (câu 1=A đúng, câu 2=C sai)
        MvcResult mcqRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/nopbai/nopBai"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examId": 1, "answers": {"1": "a", "2": "c"}}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(5.0))
                .andExpect(jsonPath("$.totalCorrect").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(2))
                .andReturn();

        Integer mcqResultId = ((Number) JsonPath.read(mcqRes.getResponse().getContentAsString(), "$.resultId")).intValue();
        try {
            Integer correctDetailCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ? AND is_correct = 1",
                    Integer.class, mcqResultId);
            assertEquals(1, correctDetailCount);
        } finally {
            jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", mcqResultId);
        }

        // Phần B: Tạo đề Speaking & Writing tạm -> kiểm tra is_correct IS NULL và selfEvaluationOnly=true
        String suffix = String.valueOf(System.nanoTime());
        String examCode = "WPB_SW_" + suffix;
        String spkCode = "WPB_SPK_" + suffix;
        String wrtCode = "WPB_WRT_" + suffix;

        Integer swExamId = null;
        Integer spkQid = null;
        Integer wrtQid = null;
        try {
            jdbcTemplate.update(
                    "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, 30, TRUE, 1, ?)",
                    "WPB SW Test Exam", "Temp exam for SEC-02", examCode);
            swExamId = jdbcTemplate.queryForObject("SELECT id FROM exams WHERE exam_code = ?", Integer.class, examCode);

            jdbcTemplate.update(
                    "INSERT INTO questions (content, part, part_id, question_type, question_code, sample_answer, rubric) VALUES (?, 'Speaking', 8, 'SPEAKING', ?, 'Sample speak', 'Fluency rubric')",
                    "Read the announcement aloud.", spkCode);
            spkQid = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE question_code = ?", Integer.class, spkCode);

            jdbcTemplate.update(
                    "INSERT INTO questions (content, part, part_id, question_type, question_code, sample_answer, rubric) VALUES (?, 'Writing', 9, 'WRITING', ?, 'Sample email', 'Task rubric')",
                    "Write a reply email to the customer.", wrtCode);
            wrtQid = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE question_code = ?", Integer.class, wrtCode);

            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", swExamId, spkQid);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 2)", swExamId, wrtQid);

            MvcResult swRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "skill": "MIXED",
                                      "writingResponses": {"%d": "Thank you for contacting our customer support team."}
                                    }
                                    """.formatted(swExamId, wrtQid)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.score").value(0.0))
                    .andExpect(jsonPath("$.totalCorrect").value(0))
                    .andExpect(jsonPath("$.totalQuestions").value(2))
                    .andExpect(jsonPath("$.gradingSummary.openEndedTotal").value(2))
                    .andExpect(jsonPath("$.gradingSummary.openEndedSubmitted").value(1))
                    .andExpect(jsonPath("$.gradingSummary.selfEvaluationOnly").value(true))
                    .andReturn();

            Integer swResultId = ((Number) JsonPath.read(swRes.getResponse().getContentAsString(), "$.resultId")).intValue();
            Integer nullCorrectCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ? AND is_correct IS NULL",
                    Integer.class, swResultId);
            assertEquals(2, nullCorrectCount, "Speaking/Writing tuyệt đối không chấm đúng/sai tự động (is_correct IS NULL)");
        } finally {
            deleteExamAndQuestions(swExamId, spkQid != null && wrtQid != null ? List.of(spkQid, wrtQid) : null);
        }
    }

    @Test
    @DisplayName("SEC-03: Chặn nộp bài trắng thủ công (400) nhưng cho phép autoSubmit hết giờ (0 điểm)")
    void testSec03_BlankSubmissionAndAutoSubmitRules() throws Exception {
        MockHttpSession session = loginStudent();
        int resultsBefore = countExamResults(2);

        // 1. Nộp bài trắng thủ công ({}) -> 400 Bad Request, không lưu DB
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examId": 1, "answers": {}, "autoSubmit": false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        assertEquals(resultsBefore, countExamResults(2));

        // 2. Nộp toàn bộ dấu "-" thủ công -> 400 Bad Request, không lưu DB
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examId": 1, "answers": {"1": "-", "2": "-"}, "autoSubmit": false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        assertEquals(resultsBefore, countExamResults(2));

        // 3. Tự động nộp bài khi hết giờ (autoSubmit=true, answers=null) -> 200 OK, 0.0 điểm, lưu 1 bản ghi sạch
        MvcResult autoRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examId": 1, "answers": null, "autoSubmit": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(0.0))
                .andExpect(jsonPath("$.totalCorrect").value(0))
                .andExpect(jsonPath("$.totalQuestions").value(2))
                .andReturn();

        Integer autoResultId = ((Number) JsonPath.read(autoRes.getResponse().getContentAsString(), "$.resultId")).intValue();
        try {
            assertEquals(resultsBefore + 1, countExamResults(2));
            Integer detailCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ?", Integer.class, autoResultId);
            assertEquals(2, detailCount);
        } finally {
            jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", autoResultId);
        }
    }

    @Test
    @DisplayName("SEC-04: Từ chối questionId lạ/sai đề và không làm lệch mẫu số khi trùng questionIds")
    void testSec04_RejectForeignAndInvalidQuestionIdsWithoutSkewingDenominator() throws Exception {
        MockHttpSession session = loginStudent();
        int resultsBefore = countExamResults(2);

        String suffix = String.valueOf(System.nanoTime());
        String foreignExamCode = "WPB_FOREIGN_" + suffix;
        String foreignQCode = "WPB_FQ_" + suffix;
        Integer foreignExamId = null;
        Integer foreignQid = null;

        try {
            jdbcTemplate.update(
                    "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, 30, TRUE, 1, ?)",
                    "Foreign Exam", "Temp foreign exam", foreignExamCode);
            foreignExamId = jdbcTemplate.queryForObject(
                    "SELECT id FROM exams WHERE exam_code = ?", Integer.class, foreignExamCode);

            jdbcTemplate.update(
                    "INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, part, part_id, question_type, question_code) VALUES (?, 'a', 'b', 'c', 'd', 'A', 'Part 5', 5, 'MCQ', ?)",
                    "Foreign question", foreignQCode);
            foreignQid = jdbcTemplate.queryForObject(
                    "SELECT id FROM questions WHERE question_code = ?", Integer.class, foreignQCode);

            jdbcTemplate.update(
                    "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", foreignExamId, foreignQid);

            // 1. Gửi questionId thuộc đề khác trong answers -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "answers": {"1": "A", "%d": "A"}}
                                    """.formatted(foreignQid)))
                    .andExpect(status().isBadRequest());

            // 2. Gửi questionId không tồn tại trong answers -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "answers": {"1": "A", "999999": "A"}}
                                    """))
                    .andExpect(status().isBadRequest());

            // 3. Gửi questionId lạ trong questionIds -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "answers": {"1": "A"}, "questionIds": [1, %d]}
                                    """.formatted(foreignQid)))
                    .andExpect(status().isBadRequest());

            // 4. Gửi questionIds sai kiểu hoặc chứa phần tử không phải số -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "answers": {"1": "A"}, "questionIds": [1, "invalid"]}
                                    """))
                    .andExpect(status().isBadRequest());

            // 5. Gửi questionId lạ trong writingResponses / speakingResponses -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "answers": {"1": "A"}, "writingResponses": {"%d": "hack"}}
                                    """.formatted(foreignQid)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "answers": {"1": "A"}, "speakingResponses": {"%d": {"durationSeconds": 5}}}
                                    """.formatted(foreignQid)))
                    .andExpect(status().isBadRequest());

            // Không có dòng nào bị ghi sai vào exam_results
            assertEquals(resultsBefore, countExamResults(2));

            // 6. Trùng questionIds [1, 1] ở PRACTICE không làm nhân đôi mẫu số (vẫn totalQuestions = 1)
            MvcResult dupQRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "sectionMode": "PRACTICE", "selectedParts": ["Part 5"], "answers": {"1": "A"}, "questionIds": [1, 1], "flaggedIds": [1, 1, 999999]}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCorrect").value(1))
                    .andExpect(jsonPath("$.totalQuestions").value(1))
                    .andExpect(jsonPath("$.score").value(10.0))
                    .andReturn();

            Integer dupQResultId = ((Number) JsonPath.read(dupQRes.getResponse().getContentAsString(), "$.resultId")).intValue();
            try {
                Integer detailCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ?", Integer.class, dupQResultId);
                assertEquals(1, detailCount);
            } finally {
                jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", dupQResultId);
            }
        } finally {
            deleteExamAndQuestions(foreignExamId, foreignQid != null ? List.of(foreignQid) : null);
        }
    }

    @Test
    @DisplayName("SEC-05: submissionId trùng lặp trả kết quả cũ với duplicateIgnored=true và không tạo dòng DB trùng")
    void testSec05_IdempotentSubmissionIdPreventsDuplicateRows() throws Exception {
        MockHttpSession session = loginStudent();
        int resultsBefore = countExamResults(2);
        String submissionId = "wpb-sec05-" + System.nanoTime();

        MvcResult firstRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examId": 1, "submissionId": "%s", "answers": {"1": "A", "2": "A"}}
                                """.formatted(submissionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(10.0))
                .andExpect(jsonPath("$.totalCorrect").value(2))
                .andReturn();

        Integer firstResultId = ((Number) JsonPath.read(firstRes.getResponse().getContentAsString(), "$.resultId")).intValue();
        try {
            assertEquals(resultsBefore + 1, countExamResults(2));

            // Gửi lại cùng submissionId kể cả kèm đáp án khác -> trả lại đúng resultId cũ, không tạo dòng mới
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId": 1, "submissionId": "%s", "answers": {"1": "C", "2": "C"}}
                                    """.formatted(submissionId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.duplicateIgnored").value(true))
                    .andExpect(jsonPath("$.resultId").value(firstResultId))
                    .andExpect(jsonPath("$.score").value(10.0))
                    .andExpect(jsonPath("$.totalCorrect").value(2));

            assertEquals(resultsBefore + 1, countExamResults(2));
            Integer detailCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ?", Integer.class, firstResultId);
            assertEquals(2, detailCount);
        } finally {
            jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", firstResultId);
        }
    }
}
