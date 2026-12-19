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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử WP-E – Secure Exam Question Scope & Grading:
 * - FULL-01..FULL-08: Bảo vệ FULL_TEST & Section khỏi thao túng questionIds / selectedParts / skill
 * - PRAC-01..PRAC-08: Bảo vệ PRACTICE (Part, multi-Part, Topic, Level, Limit, duplicate/invalid IDs, autoSubmit)
 * - SW-01..SW-04: Bảo vệ Speaking/Writing (lưu submission riêng, is_correct IS NULL, không trộn vào MCQ)
 */
@SpringBootTest
@AutoConfigureMockMvc
class WpESecureQuestionScopeTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private record Fixture(
            Integer mainExamId,
            Integer foreignExamId,
            Integer hiddenExamId,
            List<Integer> listeningIds,
            List<Integer> part1Ids,
            List<Integer> readingIds,
            List<Integer> part5Topic1Level1Ids,
            List<Integer> part5Topic2Level2Ids,
            Integer foreignQuestionId,
            Integer hiddenQuestionId,
            Integer speakingQid1,
            Integer speakingQid2,
            Integer writingQid1,
            Integer writingQid2,
            List<Integer> allCreatedQuestionIds,
            List<Integer> allCreatedExamIds
    ) {}

    private MockHttpSession loginStudent() throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
    }

    private int countStudentResults(int userId) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = ?", Integer.class, userId);
        return cnt != null ? cnt : 0;
    }

    private int insertExam(String title, String code, boolean isPublic) {
        jdbcTemplate.update(
                "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, 120, ?, 1, ?)",
                title, "WP-E test exam", isPublic, code
        );
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM exams WHERE exam_code = ?", Integer.class, code);
        assertNotNull(id);
        return id;
    }

    private int insertQuestion(String code, String part, int partId, String qType, String correctAns, Integer topicId, Integer levelId) {
        jdbcTemplate.update(
                "INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id, question_code, sample_answer, rubric) "
                        + "VALUES (?, 'Option A', 'Option B', 'Option C', 'Option D', ?, 'Explanation', ?, ?, ?, ?, ?, ?, 'Sample', 'Rubric')",
                "Question " + code, correctAns, part, partId, qType, topicId, levelId, code
        );
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE question_code = ?", Integer.class, code);
        assertNotNull(id);
        return id;
    }

    private Fixture createComprehensiveFixture() {
        String sfx = String.valueOf(System.nanoTime());
        List<Integer> allQs = new ArrayList<>();
        List<Integer> allExams = new ArrayList<>();

        int mainExamId = insertExam("WPE Main Exam " + sfx, "WPE_MAIN_" + sfx, true);
        int foreignExamId = insertExam("WPE Foreign Exam " + sfx, "WPE_FOREIGN_" + sfx, true);
        int hiddenExamId = insertExam("WPE Hidden Exam " + sfx, "WPE_HIDDEN_" + sfx, false);
        allExams.addAll(List.of(mainExamId, foreignExamId, hiddenExamId));

        List<Integer> listeningIds = new ArrayList<>();
        List<Integer> part1Ids = new ArrayList<>();
        List<Integer> readingIds = new ArrayList<>();
        List<Integer> p5T1L1 = new ArrayList<>();
        List<Integer> p5T2L2 = new ArrayList<>();

        int order = 1;
        // 100 Listening questions: Part 1 (20), Part 2 (30), Part 3 (25), Part 4 (25), answer = A
        for (int i = 1; i <= 20; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P1_" + i, "Part 1", 1, "MCQ", "A", 1, 1);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            listeningIds.add(qid);
            part1Ids.add(qid);
            allQs.add(qid);
        }
        for (int i = 1; i <= 30; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P2_" + i, "Part 2", 2, "MCQ", "A", 1, 1);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            listeningIds.add(qid);
            allQs.add(qid);
        }
        for (int i = 1; i <= 25; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P3_" + i, "Part 3", 3, "MCQ", "A", 2, 2);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            listeningIds.add(qid);
            allQs.add(qid);
        }
        for (int i = 1; i <= 25; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P4_" + i, "Part 4", 4, "MCQ", "A", 2, 2);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            listeningIds.add(qid);
            allQs.add(qid);
        }

        // 20 Reading questions: Part 5 (10: 5 Topic1/Level1, 5 Topic2/Level2), Part 6 (5), Part 7 (5), answer = B
        for (int i = 1; i <= 5; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P5A_" + i, "Part 5", 5, "MCQ", "B", 1, 1);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            readingIds.add(qid);
            p5T1L1.add(qid);
            allQs.add(qid);
        }
        for (int i = 1; i <= 5; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P5B_" + i, "Part 5", 5, "MCQ", "B", 2, 2);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            readingIds.add(qid);
            p5T2L2.add(qid);
            allQs.add(qid);
        }
        for (int i = 1; i <= 5; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P6_" + i, "Part 6", 6, "MCQ", "B", 1, 2);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            readingIds.add(qid);
            allQs.add(qid);
        }
        for (int i = 1; i <= 5; i++) {
            int qid = insertQuestion("WPE_" + sfx + "_P7_" + i, "Part 7", 7, "MCQ", "B", 2, 1);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mainExamId, qid, order++);
            readingIds.add(qid);
            allQs.add(qid);
        }

        // Configure 2 DB Sections on mainExam: LISTENING (100) + READING (20)
        jdbcTemplate.update(
                "INSERT INTO exam_sections (exam_id, skill, title, description, duration_minutes, question_count, sort_order) VALUES (?, 'LISTENING', 'Listening', '100 Q', 45, 100, 1)",
                mainExamId);
        jdbcTemplate.update(
                "INSERT INTO exam_sections (exam_id, skill, title, description, duration_minutes, question_count, sort_order) VALUES (?, 'READING', 'Reading', '20 Q', 75, 20, 2)",
                mainExamId);

        int foreignQid = insertQuestion("WPE_" + sfx + "_FOREIGN", "Part 5", 5, "MCQ", "A", 1, 1);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", foreignExamId, foreignQid);
        allQs.add(foreignQid);

        int hiddenQid = insertQuestion("WPE_" + sfx + "_HIDDEN", "Part 5", 5, "MCQ", "A", 1, 1);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", hiddenExamId, hiddenQid);
        allQs.add(hiddenQid);

        int spkQ1 = insertQuestion("WPE_" + sfx + "_SPK1", "Speaking", 8, "SPEAKING", null, 1, 1);
        int spkQ2 = insertQuestion("WPE_" + sfx + "_SPK2", "Speaking", 8, "SPEAKING", null, 2, 2);
        int wrtQ1 = insertQuestion("WPE_" + sfx + "_WRT1", "Writing", 9, "WRITING", null, 1, 1);
        int wrtQ2 = insertQuestion("WPE_" + sfx + "_WRT2", "Writing", 9, "WRITING", null, 2, 2);
        allQs.addAll(List.of(spkQ1, spkQ2, wrtQ1, wrtQ2));

        return new Fixture(
                mainExamId, foreignExamId, hiddenExamId,
                listeningIds, part1Ids, readingIds, p5T1L1, p5T2L2,
                foreignQid, hiddenQid, spkQ1, spkQ2, wrtQ1, wrtQ2,
                allQs, allExams
        );
    }

    private void cleanupFixture(Fixture f) {
        if (f == null) return;
        for (Integer eid : f.allCreatedExamIds()) {
            jdbcTemplate.update("DELETE FROM speaking_submissions WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM writing_submissions WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exam_drafts WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exam_results WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exam_sections WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exams WHERE id = ?", eid);
        }
        for (Integer qid : f.allCreatedQuestionIds()) {
            jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
        }
    }

    private String toJsonArray(List<Integer> ids) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(ids.get(i));
        }
        return sb.append("]").toString();
    }

    private String toAnswersJson(List<Integer> ids, String answer) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(ids.get(i)).append("\":\"").append(answer).append("\"");
        }
        return sb.append("}").toString();
    }

    @Test
    @DisplayName("FULL-01..08: Bảo vệ phạm vi & mẫu số FULL_TEST (100 câu, Section, toàn đề, foreign/duplicate/blank/autoSubmit)")
    void testFullTestQuestionScopeAndDenominatorIntegrity() throws Exception {
        Fixture f = createComprehensiveFixture();
        MockHttpSession session = loginStudent();
        try {
            // FULL-01: Section Listening 100 câu, Client chỉ gửi 10 questionIds đúng -> vẫn chấm đủ mẫu số 100
            List<Integer> firstTen = f.listeningIds().subList(0, 10);
            MvcResult full01Res = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "sectionMode": "FULL_TEST",
                                      "skill": "LISTENING",
                                      "questionIds": %s,
                                      "answers": %s
                                    }
                                    """.formatted(f.mainExamId(), toJsonArray(firstTen), toAnswersJson(firstTen, "A"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(100))
                    .andExpect(jsonPath("$.totalCorrect").value(10))
                    .andExpect(jsonPath("$.score").value(1.0))
                    .andExpect(jsonPath("$.details.length()").value(100))
                    .andReturn();
            Integer full01Id = ((Number) JsonPath.read(full01Res.getResponse().getContentAsString(), "$.resultId")).intValue();
            assertEquals(100, jdbcTemplate.queryForObject(
                    "SELECT total_questions FROM exam_results WHERE id = ?", Integer.class, full01Id));
            assertEquals(100, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ?", Integer.class, full01Id));

            int countBeforeRejects = countStudentResults(2);

            // FULL-02: Client gửi questionIds thuộc đề thi khác (public & hidden) -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"LISTENING","questionIds":[%d,%d],"answers":{"%d":"A"}}
                                    """.formatted(f.mainExamId(), f.listeningIds().get(0), f.foreignQuestionId(), f.listeningIds().get(0))))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","answers":{"%d":"A"}}
                                    """.formatted(f.mainExamId(), f.hiddenQuestionId())))
                    .andExpect(status().isBadRequest());

            // FULL-03: Client gửi questionIds không tồn tại -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","questionIds":[%d,999999],"answers":{"%d":"A"}}
                                    """.formatted(f.mainExamId(), f.listeningIds().get(0), f.listeningIds().get(0))))
                    .andExpect(status().isBadRequest());

            assertEquals(countBeforeRejects, countStudentResults(2));

            // FULL-04: Client gửi questionIds trùng lặp trong FULL_TEST -> vẫn giữ đủ 100 câu của Section
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "sectionMode": "FULL_TEST",
                                      "skill": "LISTENING",
                                      "questionIds": [%d, %d, %d],
                                      "answers": {"%d": "A"}
                                    }
                                    """.formatted(f.mainExamId(), f.listeningIds().get(0), f.listeningIds().get(0), f.listeningIds().get(1), f.listeningIds().get(0))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(100))
                    .andExpect(jsonPath("$.totalCorrect").value(1))
                    .andExpect(jsonPath("$.score").value(0.1));

            // FULL-05: Chỉ trả lời 5 câu trên 100 -> 95 câu bỏ trống vẫn nằm trong mẫu số (0.5 điểm)
            List<Integer> fiveQs = f.listeningIds().subList(0, 5);
            MvcResult full05Res = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"LISTENING","answers":%s}
                                    """.formatted(f.mainExamId(), toAnswersJson(fiveQs, "A"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(100))
                    .andExpect(jsonPath("$.totalCorrect").value(5))
                    .andExpect(jsonPath("$.score").value(0.5))
                    .andReturn();
            Integer full05Id = ((Number) JsonPath.read(full05Res.getResponse().getContentAsString(), "$.resultId")).intValue();
            assertEquals(95, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ? AND is_correct = 0", Integer.class, full05Id));

            int countBefore06 = countStudentResults(2);

            // FULL-06: skill hoặc selectedParts không phù hợp với đề -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"SPEAKING","autoSubmit":true}
                                    """.formatted(f.mainExamId())))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"LISTENING","selectedParts":["Part 5"],"answers":{"%d":"A"}}
                                    """.formatted(f.mainExamId(), f.listeningIds().get(0))))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":1,"sectionMode":"FULL_TEST","selectedParts":["Part 1"],"answers":{"1":"A"}}
                                    """))
                    .andExpect(status().isBadRequest());
            assertEquals(countBefore06, countStudentResults(2));

            // FULL-07: Làm toàn bộ đề (LISTENING 100 + READING 20 = 120) nhưng cố bỏ Section READING
            // 07a: Gửi questionIds chỉ gồm LISTENING -> vẫn chấm đủ 120 câu cả 2 Section
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "sectionMode": "FULL_TEST",
                                      "skill": "ALL",
                                      "questionIds": %s,
                                      "answers": %s
                                    }
                                    """.formatted(f.mainExamId(), toJsonArray(f.listeningIds()), toAnswersJson(f.listeningIds().subList(0, 12), "A"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(120))
                    .andExpect(jsonPath("$.gradingSummary.listeningTotal").value(100))
                    .andExpect(jsonPath("$.gradingSummary.readingTotal").value(20))
                    .andExpect(jsonPath("$.score").value(1.0));
            // 07b: Gửi selectedParts chỉ gồm Listening trong chế độ FULL_TEST toàn bộ đề -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"ALL","selectedParts":["Part 1","Part 2","Part 3","Part 4"],"answers":{"%d":"A"}}
                                    """.formatted(f.mainExamId(), f.listeningIds().get(0))))
                    .andExpect(status().isBadRequest());
            // 07c: Nộp đáp án câu Reading khi đang làm Section LISTENING -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"LISTENING","answers":{"%d":"B"}}
                                    """.formatted(f.mainExamId(), f.readingIds().get(0))))
                    .andExpect(status().isBadRequest());

            // FULL-08: Nộp bài tự động khi hết giờ trên Section 100 câu -> 200 OK, 0.0 điểm, 100 chi tiết
            MvcResult autoRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"FULL_TEST","skill":"LISTENING","answers":null,"autoSubmit":true}
                                    """.formatted(f.mainExamId())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(0.0))
                    .andExpect(jsonPath("$.totalCorrect").value(0))
                    .andExpect(jsonPath("$.totalQuestions").value(100))
                    .andReturn();
            Integer autoId = ((Number) JsonPath.read(autoRes.getResponse().getContentAsString(), "$.resultId")).intValue();
            assertEquals(100, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ?", Integer.class, autoId));
        } finally {
            cleanupFixture(f);
        }
    }

    @Test
    @DisplayName("PRAC-01..08: Bảo vệ PRACTICE (1 Part, nhiều Part, Topic/Level, Limit/practiceToken, trùng/lạ ID, blank/autoSubmit)")
    void testPracticeQuestionScopeAndFilterIntegrity() throws Exception {
        Fixture f = createComprehensiveFixture();
        MockHttpSession session = loginStudent();
        try {
            // PRAC-01: Luyện tập 1 Part hợp lệ (Part 5 gồm 10 câu, đúng 6 câu)
            List<Integer> allPart5 = new ArrayList<>();
            allPart5.addAll(f.part5Topic1Level1Ids());
            allPart5.addAll(f.part5Topic2Level2Ids());
            MvcResult prac01 = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 5"],"answers":%s}
                                    """.formatted(f.mainExamId(), toAnswersJson(allPart5.subList(0, 6), "B"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sectionMode").value("PRACTICE"))
                    .andExpect(jsonPath("$.totalQuestions").value(10))
                    .andExpect(jsonPath("$.totalCorrect").value(6))
                    .andExpect(jsonPath("$.score").value(6.0))
                    .andReturn();
            Integer prac01Id = ((Number) JsonPath.read(prac01.getResponse().getContentAsString(), "$.resultId")).intValue();
            assertEquals("PRACTICE", jdbcTemplate.queryForObject(
                    "SELECT exam_type FROM exam_results WHERE id = ?", String.class, prac01Id));

            // PRAC-02: Luyện tập nhiều Part hợp lệ (Part 1: 20 câu + Part 5: 10 câu = 30 câu)
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 1","Part 5"],"answers":{"%d":"A","%d":"B"}}
                                    """.formatted(f.mainExamId(), f.part1Ids().get(0), f.part5Topic1Level1Ids().get(0))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(30))
                    .andExpect(jsonPath("$.totalCorrect").value(2));

            int countBeforeBadPrac = countStudentResults(2);

            // PRAC-03: Chọn Part 1 nhưng gửi questionId hoặc answers của Part 5 -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 1"],"questionIds":[%d],"answers":{"%d":"B"}}
                                    """.formatted(f.mainExamId(), f.part5Topic1Level1Ids().get(0), f.part5Topic1Level1Ids().get(0))))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 1"],"answers":{"%d":"B"}}
                                    """.formatted(f.mainExamId(), f.part5Topic1Level1Ids().get(0))))
                    .andExpect(status().isBadRequest());

            // PRAC-04: Chọn topicId=1, levelId=1 nhưng gửi câu hỏi thuộc topicId=2 / levelId=2 -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 5"],"topicId":1,"levelId":1,"questionIds":[%d],"answers":{"%d":"B"}}
                                    """.formatted(f.mainExamId(), f.part5Topic2Level2Ids().get(0), f.part5Topic2Level2Ids().get(0))))
                    .andExpect(status().isBadRequest());

            // PRAC-06: Gửi questionId không tồn tại -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 5"],"questionIds":[%d,999999],"answers":{"%d":"B"}}
                                    """.formatted(f.mainExamId(), f.part5Topic1Level1Ids().get(0), f.part5Topic1Level1Ids().get(0))))
                    .andExpect(status().isBadRequest());

            // Practice bank không đề thi (examId=null) không được lộ câu hỏi từ đề ẩn (is_public = FALSE)
            MvcResult bankRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/practice/start"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"parts\":[\"Part 5\"]}"))
                    .andExpect(status().isOk())
                    .andReturn();
            List<Integer> bankIds = JsonPath.read(bankRes.getResponse().getContentAsString(), "$.questions[*].id");
            assertFalse(bankIds.contains(f.hiddenQuestionId()), "Practice không được lấy câu hỏi thuộc đề ẩn is_public=FALSE");

            assertEquals(countBeforeBadPrac, countStudentResults(2));

            // PRAC-05: Gửi questionId trùng trong PRACTICE -> khử trùng, không tăng mẫu số
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 5"],"questionIds":[%d,%d,%d],"answers":{"%d":"B","%d":"B"}}
                                    """.formatted(f.mainExamId(),
                                    f.part5Topic1Level1Ids().get(0), f.part5Topic1Level1Ids().get(0), f.part5Topic1Level1Ids().get(1),
                                    f.part5Topic1Level1Ids().get(0), f.part5Topic1Level1Ids().get(1))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(2))
                    .andExpect(jsonPath("$.totalCorrect").value(2))
                    .andExpect(jsonPath("$.score").value(10.0));

            // PRAC-07: Nộp trắng thủ công -> 400; hết giờ autoSubmit=true -> 200 (0.0 điểm, đủ 10 câu Part 5)
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 5"],"answers":{},"autoSubmit":false}
                                    """.formatted(f.mainExamId())))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"sectionMode":"PRACTICE","selectedParts":["Part 5"],"answers":{},"autoSubmit":true}
                                    """.formatted(f.mainExamId())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(0.0))
                    .andExpect(jsonPath("$.totalQuestions").value(10));

            // PRAC-08: Khởi tạo lượt luyện tập giới hạn 10 câu trên Part 1 (có 20 câu) qua /api/practice/start -> giữ đúng mẫu số 10 câu
            MvcResult start10Res = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/practice/start"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"parts":["Part 1"],"limit":10}
                                    """.formatted(f.mainExamId())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(10))
                    .andExpect(jsonPath("$.practiceToken").isNotEmpty())
                    .andReturn();
            String pracToken = JsonPath.read(start10Res.getResponse().getContentAsString(), "$.practiceToken");
            List<Integer> issued10Ids = JsonPath.read(start10Res.getResponse().getContentAsString(), "$.questions[*].id");
            assertEquals(10, issued10Ids.size());

            // Client tự cắt questionIds xuống 2 câu khi có practiceToken -> vẫn khóa đúng 10 câu đã cấp
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "sectionMode": "PRACTICE",
                                      "skill": "MIXED",
                                      "selectedParts": ["Part 1"],
                                      "limit": 10,
                                      "practiceToken": "%s",
                                      "questionIds": %s,
                                      "answers": %s
                                    }
                                    """.formatted(f.mainExamId(), pracToken, toJsonArray(issued10Ids.subList(0, 2)),
                                    toAnswersJson(issued10Ids.subList(0, 4), "A"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(10))
                    .andExpect(jsonPath("$.totalCorrect").value(4))
                    .andExpect(jsonPath("$.score").value(4.0));
        } finally {
            cleanupFixture(f);
        }
    }

    @Test
    @DisplayName("SW-01..04: Lưu Speaking/Writing riêng biệt, is_correct IS NULL và không trộn vào điểm MCQ")
    void testSpeakingWritingIsolationAndNonMcqIntegrity() throws Exception {
        Fixture f = createComprehensiveFixture();
        String sfx = String.valueOf(System.nanoTime());
        int mixedExamId = insertExam("WPE Mixed 4-Skill " + sfx, "WPE_MIXED_" + sfx, true);
        List<Integer> p5List = f.part5Topic1Level1Ids();
        List<Integer> extraMcqIds = new ArrayList<>();
        Path uploadedRec = null;

        try {
            // Tạo đề hỗn hợp: 10 MCQ Part 5 (answer B) + 2 Speaking + 2 Writing
            int ord = 1;
            for (int i = 0; i < 10; i++) {
                int qid = insertQuestion("WPE_SW_MCQ_" + sfx + "_" + i, "Part 5", 5, "MCQ", "B", 1, 1);
                jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mixedExamId, qid, ord++);
                extraMcqIds.add(qid);
            }
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mixedExamId, f.speakingQid1(), ord++);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mixedExamId, f.speakingQid2(), ord++);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mixedExamId, f.writingQid1(), ord++);
            jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)", mixedExamId, f.writingQid2(), ord);

            MockHttpSession session = loginStudent();

            // Upload Speaking Recording
            byte[] audioBytes = new byte[64];
            Arrays.fill(audioBytes, (byte) 0x1A);
            String csrf = CsrfTestSupport.fetchToken(mockMvc, session);
            MvcResult upRes = mockMvc.perform(multipart("/api/exam/speaking/upload-recording")
                            .file(new MockMultipartFile("file", "sw01.webm", "audio/webm", audioBytes))
                            .param("examId", String.valueOf(mixedExamId))
                            .param("questionId", String.valueOf(f.speakingQid1()))
                            .param("attemptKey", "wpe_sw_att")
                            .param("durationSeconds", "19")
                            .session(session)
                            .header(CsrfTestSupport.CSRF_HEADER, csrf))
                    .andExpect(status().isOk())
                    .andReturn();
            String audioUrl = JsonPath.read(upRes.getResponse().getContentAsString(), "$.audioUrl");
            uploadedRec = Paths.get(uploadDir, "speaking-recordings", audioUrl.substring("/api/media/recordings/".length()))
                    .toAbsolutePath().normalize();

            // Save Writing Draft
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/writing/save-draft"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"questionId":%d,"attemptKey":"wpe_sw_att","responseText":"Draft writing content here"}
                                    """.formatted(mixedExamId, f.writingQid1())))
                    .andExpect(status().isOk());

            // Stage D check: Không cho gửi Speaking/Writing questionId vào bảng answers MCQ -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"examId":%d,"answers":{"%d":"A"}}
                                    """.formatted(mixedExamId, f.speakingQid1())))
                    .andExpect(status().isBadRequest());

            // SW-01..04: Nộp đề hỗn hợp 10 MCQ (đúng 5/10) + Speaking audio + Writing essay
            String essay = "Remote collaboration tools significantly enhance team efficiency across offices.";
            MvcResult mixRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "sectionMode": "FULL_TEST",
                                      "attemptKey": "wpe_sw_att",
                                      "answers": %s,
                                      "writingResponses": {"%d": "%s"},
                                      "speakingResponses": {"%d": {"audioUrl": "%s", "durationSeconds": 19}}
                                    }
                                    """.formatted(mixedExamId, toAnswersJson(extraMcqIds.subList(0, 5), "B"),
                                    f.writingQid1(), essay, f.speakingQid1(), audioUrl)))
                    .andExpect(status().isOk())
                    // SW-04: MCQ score vẫn tính chuẩn 5/10 = 5.0, không bị 4 câu S/W kéo giảm hoặc cộng điểm
                    .andExpect(jsonPath("$.totalQuestions").value(10))
                    .andExpect(jsonPath("$.totalCorrect").value(5))
                    .andExpect(jsonPath("$.score").value(5.0))
                    .andExpect(jsonPath("$.gradingSummary.openEndedTotal").value(4))
                    .andExpect(jsonPath("$.gradingSummary.openEndedSubmitted").value(2))
                    .andReturn();

            Integer mixResultId = ((Number) JsonPath.read(mixRes.getResponse().getContentAsString(), "$.resultId")).intValue();

            // SW-01 & SW-02 & SW-03: Kiểm tra trực tiếp Database
            assertEquals(audioUrl, jdbcTemplate.queryForObject(
                    "SELECT audio_response_url FROM user_exam_details WHERE user_exam_id = ? AND questions_id = ?",
                    String.class, mixResultId, f.speakingQid1()));
            assertEquals(mixResultId, jdbcTemplate.queryForObject(
                    "SELECT exam_result_id FROM speaking_submissions WHERE exam_id = ? AND question_id = ?",
                    Integer.class, mixedExamId, f.speakingQid1()));

            assertEquals(essay, jdbcTemplate.queryForObject(
                    "SELECT response_text FROM user_exam_details WHERE user_exam_id = ? AND questions_id = ?",
                    String.class, mixResultId, f.writingQid1()));
            assertEquals(Boolean.FALSE, jdbcTemplate.queryForObject(
                    "SELECT is_draft FROM writing_submissions WHERE exam_id = ? AND question_id = ?",
                    Boolean.class, mixedExamId, f.writingQid1()));
            assertEquals(mixResultId, jdbcTemplate.queryForObject(
                    "SELECT exam_result_id FROM writing_submissions WHERE exam_id = ? AND question_id = ?",
                    Integer.class, mixedExamId, f.writingQid1()));

            // SW-03: Toàn bộ 4 câu Speaking/Writing phải lưu is_correct IS NULL
            assertEquals(4, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ? AND question_type IN ('SPEAKING', 'WRITING') AND is_correct IS NULL",
                    Integer.class, mixResultId));
            // 10 câu MCQ vẫn lưu đầy đủ trong user_exam_details
            assertEquals(10, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ? AND question_type = 'MCQ'",
                    Integer.class, mixResultId));
            assertNotNull(p5List);
        } finally {
            if (uploadedRec != null) {
                Files.deleteIfExists(uploadedRec);
            }
            jdbcTemplate.update("DELETE FROM speaking_submissions WHERE exam_id = ?", mixedExamId);
            jdbcTemplate.update("DELETE FROM writing_submissions WHERE exam_id = ?", mixedExamId);
            jdbcTemplate.update("DELETE FROM exam_results WHERE exam_id = ?", mixedExamId);
            jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", mixedExamId);
            jdbcTemplate.update("DELETE FROM exams WHERE id = ?", mixedExamId);
            for (Integer qid : extraMcqIds) {
                jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
            }
            cleanupFixture(f);
        }
    }
}
