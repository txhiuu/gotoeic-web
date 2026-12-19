package com.nhom5.toeicbackend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.nhom5.toeicbackend.dao.ExamResultDAO;
import com.nhom5.toeicbackend.model.ExamResult;
import com.nhom5.toeicbackend.service.NopBaiServiceImpl;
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

import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử WP-D – Typed DTO & Learner Data Protection:
 * - DTO-01: Learner Question Response (đệ quy không chứa correctAnswer/explanation/rubric/...)
 * - DTO-02: Nested Stimulus & documents[] an toàn
 * - DTO-03: Question Types (Listening, Reading, Speaking, Writing)
 * - DTO-04: Review After Submission (status = SUBMITTED)
 * - DTO-05: Review Before Submission (status != SUBMITTED bị từ chối)
 * - DTO-06: Review IDOR giữa Student A & Student B
 * - DTO-07: Hidden Draft Questions không lộ cho Guest/Student nhưng vẫn mở cho Admin & giữ câu dùng chung public
 * - DTO-08: Practice Start khi examId == null & khi examId public (giữ practiceToken WP-E)
 * - DTO-09: API Contract & OpenAPI Schema Regression
 */
@SpringBootTest
@AutoConfigureMockMvc
class WpDTypedDtoAndLearnerProtectionTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Set<String> FORBIDDEN_LEARNER_KEYS = Set.of(
            "correctAnswer",
            "correct_answer",
            "explanation",
            "explanationDetail",
            "explanation_detail",
            "transcriptEn",
            "transcript_en",
            "transcriptVi",
            "transcript_vi",
            "translationVi",
            "translation_vi",
            "stimulusTranslationVi",
            "stimulus_translation_vi",
            "sampleAnswer",
            "sample_answer",
            "rubric",
            "ownTranscriptEn",
            "ownTranscriptVi",
            "ownPassageText"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ExamResultDAO examResultDAO;

    @Autowired
    private NopBaiServiceImpl nopBaiServiceImpl;

    private record DtoFixture(
            Integer publicExamId,
            Integer draftExamId,
            Integer stimulusReadingId,
            Integer stimulusListeningId,
            Integer qListeningP2Id,
            Integer qListeningP3Id,
            Integer qReadingP7Id,
            Integer qSpeakingId,
            Integer qWritingId,
            Integer qDraftOnlyId,
            Integer qSharedDraftAndPublicId,
            Integer qStandaloneId,
            List<Integer> allQuestionIds,
            List<Integer> allStimulusIds,
            List<Integer> allExamIds
    ) {}

    private DtoFixture createFixture() {
        String tag = String.valueOf(System.nanoTime());
        List<Integer> qIds = new ArrayList<>();
        List<Integer> sIds = new ArrayList<>();
        List<Integer> eIds = new ArrayList<>();

        int publicExamId = insertExam("WPD Public Exam " + tag, "WPD_PUB_" + tag, true);
        int draftExamId = insertExam("WPD Draft Exam " + tag, "WPD_DRAFT_" + tag, false);
        eIds.add(publicExamId);
        eIds.add(draftExamId);

        String readingDocs = """
                [
                  {
                    "docType": "Email",
                    "title": "WPD Safe Doc Title %s",
                    "header": "From: HR",
                    "body": "Please attend the quarterly briefing.",
                    "translationVi": "SECRET_DOC_TRANSLATION_%s"
                  }
                ]
                """.formatted(tag, tag);

        int stimReadId = insertStimulus(
                "WPD_STIM_R_" + tag, 7, "READING", "SINGLE_PASSAGE",
                "WPD Reading Stimulus " + tag, "Safe passage body " + tag, readingDocs,
                "SECRET_STIM_TRANSLATION_" + tag, null, null, null, null
        );
        int stimListenId = insertStimulus(
                "WPD_STIM_L_" + tag, 3, "LISTENING", "AUDIO_GROUP",
                "WPD Listening Stimulus " + tag, null, null,
                "SECRET_LISTEN_TRANS_" + tag, "/media/mock01/audio/p3_c01.mp3", null,
                "SECRET_AUDIO_TRANSCRIPT_EN_" + tag, "SECRET_AUDIO_TRANSCRIPT_VI_" + tag
        );
        sIds.add(stimReadId);
        sIds.add(stimListenId);

        // 1. Listening Part 2 (ẩn nội dung & đáp án)
        int qListenP2 = insertFullQuestion(
                "WPD_P2_" + tag, "SECRET_P2_CONTENT_" + tag,
                "SECRET_OPT_A_" + tag, "SECRET_OPT_B_" + tag, "SECRET_OPT_C_" + tag, null,
                "B", "SECRET_EXP_P2_" + tag, "{\"whyCorrect\":\"SECRET_DETAIL_P2\"}",
                "Part 2", 2, "MCQ", null, null, null,
                "/media/mock01/audio/p2_q01.mp3", null,
                "SECRET_Q_TRANS_EN_" + tag, "SECRET_Q_TRANS_VI_" + tag, "SECRET_Q_TRANSLATION_VI_" + tag,
                null, null, null, null, null, null, null, true, true, 1, 1
        );
        // 2. Listening Part 3 (gắn Listening Stimulus)
        int qListenP3 = insertFullQuestion(
                "WPD_P3_" + tag, "What are the speakers discussing?",
                "Budget review", "Travel plan", "Office move", "Hiring",
                "A", "SECRET_EXP_P3_" + tag, "{\"whyCorrect\":\"SECRET_DETAIL_P3\"}",
                "Part 3", 3, "MCQ", stimListenId, 1, null,
                null, null,
                "SECRET_Q_P3_EN_" + tag, "SECRET_Q_P3_VI_" + tag, "SECRET_Q_P3_TRANSLATION_" + tag,
                null, null, null, null, null, null, null, false, false, 1, 1
        );
        // 3. Reading Part 7 (gắn Reading Stimulus với documents[].translationVi)
        int qReadP7 = insertFullQuestion(
                "WPD_P7_" + tag, "Why was the email sent?",
                "Schedule briefing", "Cancel flight", "Approve refund", "Update software",
                "C", "SECRET_EXP_P7_" + tag, "{\"whyCorrect\":\"SECRET_DETAIL_P7\",\"vocabulary\":[{\"word\":\"briefing\",\"meaning\":\"hop\"}]}",
                "Part 7", 7, "MCQ", stimReadId, 1, null,
                null, null,
                null, null, "SECRET_Q_P7_TRANSLATION_" + tag,
                null, null, null, null, null, null, null, false, false, 2, 2
        );
        // 4. Speaking Task (gồm cả optionA legacy "Sample: ..." để kiểm tra chặn rò rỉ)
        int qSpeaking = insertFullQuestion(
                "WPD_SPK_" + tag, "Read the office announcement aloud.",
                "Sample: SECRET_LEGACY_SPK_SAMPLE_" + tag, "Time: Prep 45s | Read 45s", "Requirements: Clear stress", null,
                null, "SECRET_SPK_EXP_" + tag, null,
                "Speaking", 8, "SPEAKING", null, null, "Announcement text for reading aloud.",
                null, "/media/mock01/images/p1_q01.jpg",
                null, null, null,
                "SECRET_SPK_SAMPLE_" + tag, "SECRET_SPK_RUBRIC_" + tag, "Prep 45s | Read 45s", "stress, intonation",
                1, 45, 45, false, false, 1, 1
        );
        // 5. Writing Task (gồm optionA legacy "Sample: ...")
        int qWriting = insertFullQuestion(
                "WPD_WRT_" + tag, "Write one sentence about the office scene.",
                "Sample: SECRET_LEGACY_WRT_SAMPLE_" + tag, "Time: Recommended 2 mins", "Requirements: desk, laptop", null,
                null, "SECRET_WRT_EXP_" + tag, null,
                "Writing", 9, "WRITING", null, null, null,
                null, "/media/mock01/images/p1_q01.jpg",
                null, null, null,
                "SECRET_WRT_SAMPLE_" + tag, "SECRET_WRT_RUBRIC_" + tag, "Recommended 2 mins", "desk, laptop",
                1, null, null, false, false, 1, 1
        );
        // 6. Draft-only question (chỉ gắn vào draftExamId)
        int qDraftOnly = insertFullQuestion(
                "WPD_DRAFT_ONLY_" + tag, "SECRET_DRAFT_ONLY_CONTENT_" + tag,
                "Opt A", "Opt B", "Opt C", "Opt D",
                "D", "SECRET_DRAFT_EXP_" + tag, null,
                "Part 5", 5, "MCQ", null, null, null,
                null, null, null, null, null,
                null, null, null, null, null, null, null, false, false, 1, 1
        );
        // 7. Shared question (gắn CẢ draftExamId lẫn publicExamId)
        int qShared = insertFullQuestion(
                "WPD_SHARED_" + tag, "WPD Shared Question " + tag,
                "Opt A", "Opt B", "Opt C", "Opt D",
                "A", "SECRET_SHARED_EXP_" + tag, null,
                "Part 5", 5, "MCQ", null, null, null,
                null, null, null, null, null,
                null, null, null, null, null, null, null, false, false, 1, 1
        );
        // 8. Standalone public bank question (không gắn exam nào)
        int qStandalone = insertFullQuestion(
                "WPD_STANDALONE_" + tag, "WPD Standalone Question " + tag,
                "Opt A", "Opt B", "Opt C", "Opt D",
                "C", "SECRET_STANDALONE_EXP_" + tag, null,
                "Part 5", 5, "MCQ", null, null, null,
                null, null, null, null, null,
                null, null, null, null, null, null, null, false, false, 1, 1
        );

        qIds.addAll(List.of(qListenP2, qListenP3, qReadP7, qSpeaking, qWriting, qDraftOnly, qShared, qStandalone));

        // Link to publicExam: qListenP2, qListenP3, qReadP7, qSpeaking, qWriting, qShared
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", publicExamId, qListenP2);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 2)", publicExamId, qListenP3);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 3)", publicExamId, qReadP7);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 4)", publicExamId, qSpeaking);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 5)", publicExamId, qWriting);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 6)", publicExamId, qShared);

        // Link to draftExam: draftExamId < publicExamId? Wait: draftExamId > publicExamId here, link both qDraftOnly & qShared
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 1)", draftExamId, qDraftOnly);
        jdbcTemplate.update("INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, 2)", draftExamId, qShared);

        return new DtoFixture(
                publicExamId, draftExamId, stimReadId, stimListenId,
                qListenP2, qListenP3, qReadP7, qSpeaking, qWriting,
                qDraftOnly, qShared, qStandalone,
                qIds, sIds, eIds
        );
    }

    private void cleanupFixture(DtoFixture f) {
        for (Integer eid : f.allExamIds()) {
            jdbcTemplate.update("DELETE FROM speaking_submissions WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM writing_submissions WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exam_drafts WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exam_results WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exam_sections WHERE exam_id = ?", eid);
            jdbcTemplate.update("DELETE FROM exams WHERE id = ?", eid);
        }
        for (Integer qid : f.allQuestionIds()) {
            jdbcTemplate.update("DELETE FROM user_exam_details WHERE questions_id = ?", qid);
            jdbcTemplate.update("DELETE FROM exams_questions WHERE question_id = ?", qid);
            jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
        }
        for (Integer sid : f.allStimulusIds()) {
            jdbcTemplate.update("DELETE FROM stimuli WHERE id = ?", sid);
        }
    }

    private int insertExam(String title, String code, boolean isPublic) {
        jdbcTemplate.update(
                "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, 120, ?, 1, ?)",
                title, "WP-D test exam", isPublic, code
        );
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM exams WHERE exam_code = ?", Integer.class, code);
        assertNotNull(id);
        return id;
    }

    private int insertStimulus(
            String code, int partId, String skill, String stimType,
            String title, String contentText, String docsJson,
            String translationVi, String audioUrl, String imageUrl,
            String transcriptEn, String transcriptVi) {
        jdbcTemplate.update(
                "INSERT INTO stimuli (stimulus_code, part_id, skill, stimulus_type, title, content_text, documents_json, translation_vi, audio_url, image_url, transcript_en, transcript_vi) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                code, partId, skill, stimType, title, contentText, docsJson, translationVi, audioUrl, imageUrl, transcriptEn, transcriptVi
        );
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM stimuli WHERE stimulus_code = ?", Integer.class, code);
        assertNotNull(id);
        return id;
    }

    private int insertFullQuestion(
            String code, String content,
            String optA, String optB, String optC, String optD,
            String correctAns, String explanation, String expDetail,
            String part, int partId, String qType, Integer stimulusId, Integer stimOrder, String passageText,
            String audioUrl, String imageUrl,
            String transcriptEn, String transcriptVi, String translationVi,
            String sampleAnswer, String rubric, String timeNote, String keywords,
            Integer taskNumber, Integer prepSeconds, Integer responseSeconds,
            boolean hideOpts, boolean hideContent, Integer topicId, Integer levelId) {
        jdbcTemplate.update(
                "INSERT INTO questions (question_code, content, option_a, option_b, option_c, option_d, correct_answer, explanation, explanation_detail, "
                        + "part, part_id, question_type, stimulus_id, stimulus_order, passage_text, audio_url, image_url, "
                        + "transcript_en, transcript_vi, translation_vi, sample_answer, rubric, time_note, keywords, "
                        + "task_number, prep_seconds, response_seconds, hide_options_during_test, hide_content_during_test, topic_id, level_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                code, content, optA, optB, optC, optD, correctAns, explanation, expDetail,
                part, partId, qType, stimulusId, stimOrder, passageText, audioUrl, imageUrl,
                transcriptEn, transcriptVi, translationVi, sampleAnswer, rubric, timeNote, keywords,
                taskNumber, prepSeconds, responseSeconds, hideOpts, hideContent, topicId, levelId
        );
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM questions WHERE question_code = ?", Integer.class, code);
        assertNotNull(id);
        return id;
    }

    private void assertNoForbiddenKeysRecursively(String jsonBody, String contextLabel) throws Exception {
        JsonNode root = MAPPER.readTree(jsonBody);
        walkAndAssertNoForbiddenKeys(root, "$", contextLabel);
    }

    private void walkAndAssertNoForbiddenKeys(JsonNode node, String path, String contextLabel) {
        if (node == null) return;
        if (node.isObject()) {
            Iterator<String> fieldNames = node.fieldNames();
            while (fieldNames.hasNext()) {
                String key = fieldNames.next();
                assertFalse(
                        FORBIDDEN_LEARNER_KEYS.contains(key),
                        contextLabel + ": Rò rỉ trường nhạy cảm '" + key + "' tại JSON path " + path + "." + key
                );
                walkAndAssertNoForbiddenKeys(node.get(key), path + "." + key, contextLabel);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                walkAndAssertNoForbiddenKeys(node.get(i), path + "[" + i + "]", contextLabel);
            }
        }
    }

    private MockHttpSession loginStudent() throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
    }

    private MockHttpSession loginOtherStudent() throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, "other@gmail.com", "matkhau_rieng");
    }

    private MockHttpSession loginAdmin() throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
    }

    @Test
    @DisplayName("DTO-01/02/03: Learner Typed DTO không rò rỉ đáp án/transcript/sample/rubric trên Question & Stimulus ở mọi kỹ năng")
    void testLearnerTypedDtosAcrossEndpointsStimuliAndQuestionTypes() throws Exception {
        DtoFixture f = createFixture();
        MockHttpSession studentSession = loginStudent();
        try {
            // DTO-01: Kiểm tra toàn bộ JSON đệ quy trên GET /api/exams/{id}, GET /api/exam/info/{id}, GET /api/questions/{id}
            String examJson = mockMvc.perform(get("/api/exams/" + f.publicExamId()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questions.length()").value(6))
                    .andExpect(jsonPath("$.stimuli.length()").value(2))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(examJson, "GET /api/exams/{id}");
            assertFalse(examJson.contains("SECRET_"), "Tuyệt đối không rò rỉ nội dung bí mật trong GET /api/exams/{id}");

            String infoJson = mockMvc.perform(get("/api/exam/info/" + f.publicExamId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.examId").value(f.publicExamId()))
                    .andExpect(jsonPath("$.totalQuestions").value(6))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(infoJson, "GET /api/exam/info/{id}");
            assertFalse(infoJson.contains("SECRET_"), "Tuyệt đối không rò rỉ nội dung bí mật trong GET /api/exam/info/{id}");

            // DTO-02: Nested Stimulus vẫn hiển thị nội dung & media hợp lệ, documents[] chỉ chứa field an toàn
            List<Map<String, Object>> stimuli = JsonPath.read(examJson, "$.stimuli");
            assertEquals(2, stimuli.size());
            Map<String, Object> listenStim = stimuli.stream()
                    .filter(s -> f.stimulusListeningId().equals(((Number) s.get("id")).intValue()))
                    .findFirst().orElseThrow();
            assertEquals("/media/mock01/audio/p3_c01.mp3", listenStim.get("audioUrl"));

            Map<String, Object> readStim = stimuli.stream()
                    .filter(s -> f.stimulusReadingId().equals(((Number) s.get("id")).intValue()))
                    .findFirst().orElseThrow();
            assertNotNull(readStim.get("contentText"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> readDocs = (List<Map<String, Object>>) readStim.get("documents");
            assertEquals(1, readDocs.size());
            assertEquals("Email", readDocs.get(0).get("docType"));
            assertFalse(readDocs.get(0).containsKey("translationVi"));

            // DTO-03: Kiểm tra từng loại câu hỏi Listening / Reading / Speaking / Writing qua GET /api/questions/{id}
            // Listening Part 2 masked
            String p2Json = mockMvc.perform(get("/api/questions/" + f.qListeningP2Id()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").value("Listen to the audio and choose the best response."))
                    .andExpect(jsonPath("$.optionA").value("Option A"))
                    .andExpect(jsonPath("$.optionB").value("Option B"))
                    .andExpect(jsonPath("$.optionC").value("Option C"))
                    .andExpect(jsonPath("$.audioUrl").value("/media/mock01/audio/p2_q01.mp3"))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(p2Json, "DTO-03 Listening Part 2");
            assertFalse(p2Json.contains("SECRET_"));

            // Reading Part 7
            String p7Json = mockMvc.perform(get("/api/questions/" + f.qReadingP7Id()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").value("Why was the email sent?"))
                    .andExpect(jsonPath("$.documents[0].docType").value("Email"))
                    .andExpect(jsonPath("$.documents[0].translationVi").doesNotExist())
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(p7Json, "DTO-03 Reading Part 7");
            assertFalse(p7Json.contains("SECRET_"));

            // Speaking (optionA bị xóa để không lộ "Sample: ..." legacy, giữ prepSeconds/responseSeconds/keywords/timeNote)
            String spkJson = mockMvc.perform(get("/api/questions/" + f.qSpeakingId()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questionType").value("SPEAKING"))
                    .andExpect(jsonPath("$.prepSeconds").value(45))
                    .andExpect(jsonPath("$.responseSeconds").value(45))
                    .andExpect(jsonPath("$.timeNote").value("Prep 45s | Read 45s"))
                    .andExpect(jsonPath("$.keywords").value("stress, intonation"))
                    .andExpect(jsonPath("$.optionA").value(nullValue()))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(spkJson, "DTO-03 Speaking");
            assertFalse(spkJson.contains("SECRET_"));

            // Writing (optionA bị xóa để không lộ "Sample: ..." legacy)
            String wrtJson = mockMvc.perform(get("/api/questions/" + f.qWritingId()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questionType").value("WRITING"))
                    .andExpect(jsonPath("$.timeNote").value("Recommended 2 mins"))
                    .andExpect(jsonPath("$.keywords").value("desk, laptop"))
                    .andExpect(jsonPath("$.optionA").value(nullValue()))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(wrtJson, "DTO-03 Writing");
            assertFalse(wrtJson.contains("SECRET_"));
        } finally {
            cleanupFixture(f);
        }
    }

    @Test
    @DisplayName("DTO-04/05/06: Review Gate kiểm tra Session + Quyền sở hữu + exam_results.status='SUBMITTED' và chống IDOR")
    void testReviewGateOwnershipAndStatusEnforcement() throws Exception {
        DtoFixture f = createFixture();
        MockHttpSession sessionA = loginStudent(); // userId = 2
        MockHttpSession sessionB = loginOtherStudent(); // userId = 4
        Integer inProgressResultId = null;
        try {
            // DTO-04: Student A nộp bài hợp lệ -> status = 'SUBMITTED' -> xem Review đầy đủ ở cả /details và /{id}
            String submitPayload = """
                    {
                      "examId": %d,
                      "sectionMode": "FULL_TEST",
                      "skill": "ALL",
                      "answers": {"%d": "B", "%d": "A", "%d": "A"}
                    }
                    """.formatted(f.publicExamId(), f.qListeningP2Id(), f.qListeningP3Id(), f.qReadingP7Id());

            MvcResult submitRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, sessionA, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(submitPayload))
                    .andExpect(status().isOk())
                    .andReturn();
            Integer submittedResultId = ((Number) JsonPath.read(submitRes.getResponse().getContentAsString(), "$.resultId")).intValue();

            assertEquals("SUBMITTED", jdbcTemplate.queryForObject(
                    "SELECT status FROM exam_results WHERE id = ?", String.class, submittedResultId));

            String reviewDetailsJson = mockMvc.perform(get("/api/history/" + submittedResultId + "/details").session(sessionA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.status").value("SUBMITTED"))
                    .andExpect(jsonPath("$.correctAnswers['" + f.qListeningP2Id() + "']").value("B"))
                    .andExpect(jsonPath("$.correctAnswers['" + f.qReadingP7Id() + "']").value("C"))
                    .andExpect(jsonPath("$.reviewQuestions.length()").value(6))
                    .andExpect(jsonPath("$.reviewStimuli.length()").value(2))
                    .andReturn().getResponse().getContentAsString();
            assertTrue(reviewDetailsJson.contains("SECRET_EXP_P2_"));
            assertTrue(reviewDetailsJson.contains("SECRET_DETAIL_P7"));
            assertTrue(reviewDetailsJson.contains("SECRET_DOC_TRANSLATION_"));
            assertTrue(reviewDetailsJson.contains("SECRET_AUDIO_TRANSCRIPT_EN_"));
            assertTrue(reviewDetailsJson.contains("SECRET_SPK_SAMPLE_"));
            assertTrue(reviewDetailsJson.contains("SECRET_WRT_RUBRIC_"));

            mockMvc.perform(get("/api/history/" + submittedResultId).session(sessionA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.id").value(submittedResultId))
                    .andExpect(jsonPath("$.details.length()").value(6));

            // DTO-05: Tạo bản ghi exam_results ở trạng thái 'IN_PROGRESS' của chính Student A -> bị từ chối 403, không lộ đáp án
            ExamResult inProgress = new ExamResult();
            inProgress.setUserId(2);
            inProgress.setExamId(f.publicExamId());
            inProgress.setScore(0.0);
            inProgress.setTotalCorrect(0);
            inProgress.setTotalQuestions(6);
            inProgress.setExamType("MOCK");
            inProgress.setStatus("IN_PROGRESS");
            inProgress.setSectionMode("FULL_TEST");
            inProgress.setSkill("ALL");
            inProgressResultId = examResultDAO.saveAndGetId(inProgress);
            assertTrue(inProgressResultId > 0);
            examResultDAO.saveExamResultDetail(inProgressResultId, f.qReadingP7Id(), "C", true);

            for (String endpoint : new String[]{
                    "/api/history/" + inProgressResultId + "/details",
                    "/api/history/" + inProgressResultId
            }) {
                String blockedBody = mockMvc.perform(get(endpoint).session(sessionA))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.success").value(false))
                        .andExpect(jsonPath("$.correctAnswers").doesNotExist())
                        .andExpect(jsonPath("$.explanations").doesNotExist())
                        .andExpect(jsonPath("$.reviewQuestions").doesNotExist())
                        .andExpect(jsonPath("$.reviewStimuli").doesNotExist())
                        .andExpect(jsonPath("$.details").doesNotExist())
                        .andReturn().getResponse().getContentAsString();
                assertFalse(blockedBody.contains("SECRET_"));
            }
            ExamResult dbInProgress = examResultDAO.findById(inProgressResultId).orElseThrow();
            assertThrows(IllegalStateException.class, () -> nopBaiServiceImpl.buildResponseFromExistingResult(dbInProgress));

            // Guest chưa đăng nhập bị 401
            mockMvc.perform(get("/api/history/" + submittedResultId + "/details")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/api/history/" + inProgressResultId + "/details")).andExpect(status().isUnauthorized());

            // DTO-06: Student B không thể truy cập bài thi (kể cả SUBMITTED hay IN_PROGRESS) của Student A; DB không đổi
            int totalResultsBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exam_results", Integer.class);
            int totalDetailsBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_exam_details", Integer.class);

            mockMvc.perform(get("/api/history/" + submittedResultId + "/details").session(sessionB))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.reviewQuestions").doesNotExist())
                    .andExpect(jsonPath("$.correctAnswers").doesNotExist());
            mockMvc.perform(get("/api/history/" + submittedResultId).session(sessionB))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.details").doesNotExist());
            mockMvc.perform(get("/api/history/" + inProgressResultId + "/details").session(sessionB))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/history").session(sessionB).param("userId", "2"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/history/999999/details").session(sessionB))
                    .andExpect(status().isNotFound());

            assertEquals(totalResultsBefore, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exam_results", Integer.class));
            assertEquals(totalDetailsBefore, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_exam_details", Integer.class));
        } finally {
            if (inProgressResultId != null) {
                jdbcTemplate.update("DELETE FROM user_exam_details WHERE user_exam_id = ?", inProgressResultId);
                jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", inProgressResultId);
            }
            cleanupFixture(f);
        }
    }

    @Test
    @DisplayName("DTO-07/08: Bảo vệ câu hỏi thuộc đề nháp/ẩn trên Question Bank & /api/practice/start (kể cả khi dùng chung đề công khai)")
    void testHiddenDraftProtectionAndPracticeStart() throws Exception {
        DtoFixture f = createFixture();
        MockHttpSession studentSession = loginStudent();
        MockHttpSession adminSession = loginAdmin();
        try {
            // DTO-07a: GET /api/questions (không bộ lọc) ẩn qDraftOnly, giữ qShared & qStandalone, không rò rỉ đệ quy
            String unfilteredGuestJson = mockMvc.perform(get("/api/questions"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", not(hasItem(f.qDraftOnlyId()))))
                    .andExpect(jsonPath("$[*].id", hasItem(f.qSharedDraftAndPublicId())))
                    .andExpect(jsonPath("$[*].id", hasItem(f.qStandaloneId())))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(unfilteredGuestJson, "DTO-07 GET /api/questions unfiltered Guest");
            assertFalse(unfilteredGuestJson.contains("SECRET_DRAFT_ONLY_CONTENT_"));

            // DTO-07b: Question Bank công khai (/api/questions?part=Part 5) ẩn qDraftOnly, giữ qShared & qStandalone, không rò rỉ đáp án
            String guestListJson = mockMvc.perform(get("/api/questions").param("part", "Part 5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", not(hasItem(f.qDraftOnlyId()))))
                    .andExpect(jsonPath("$[*].id", hasItem(f.qSharedDraftAndPublicId())))
                    .andExpect(jsonPath("$[*].id", hasItem(f.qStandaloneId())))
                    .andReturn().getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(guestListJson, "DTO-07 GET /api/questions Guest");
            assertFalse(guestListJson.contains("SECRET_DRAFT_ONLY_CONTENT_"));

            // Câu dùng chung (draft + public) trả examId công khai, không trả draftExamId
            List<Map<String, Object>> sharedMatches = JsonPath.read(guestListJson, "$[?(@.id == " + f.qSharedDraftAndPublicId() + ")]");
            assertEquals(1, sharedMatches.size());
            assertEquals(f.publicExamId(), ((Number) sharedMatches.get(0).get("examId")).intValue());

            // Lấy đơn lẻ câu thuộc đề nháp -> Guest & Student nhận 404; câu shared/standalone vẫn mở với Learner DTO
            mockMvc.perform(get("/api/questions/" + f.qDraftOnlyId())).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/questions/" + f.qDraftOnlyId()).session(studentSession)).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/questions/" + f.qSharedDraftAndPublicId()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.examId").value(f.publicExamId()))
                    .andExpect(jsonPath("$.correctAnswer").doesNotExist());
            mockMvc.perform(get("/api/questions/" + f.qStandaloneId()).session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctAnswer").doesNotExist());

            // Đề nháp bị chặn 404 trên /api/exams/{id}, /api/exam/info/{id} và không xuất hiện trong /api/exams
            mockMvc.perform(get("/api/exams").session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(f.publicExamId())))
                    .andExpect(jsonPath("$[*].id", not(hasItem(f.draftExamId()))));
            mockMvc.perform(get("/api/exams/" + f.draftExamId()).session(studentSession)).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/exam/info/" + f.draftExamId()).session(studentSession)).andExpect(status().isNotFound());

            // Admin vẫn xem được cả qDraftOnly kèm correctAnswer/explanation qua /api/questions & /api/admin/questions
            mockMvc.perform(get("/api/questions/" + f.qDraftOnlyId()).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctAnswer").value("D"))
                    .andExpect(jsonPath("$.explanation").value(containsString("SECRET_DRAFT_EXP_")));
            mockMvc.perform(get("/api/admin/questions/" + f.qDraftOnlyId()).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.correctAnswer").value("D"))
                    .andExpect(jsonPath("$.linkedExamCount").value(1));

            // DTO-08: POST /api/practice/start với examId == null không trả câu thuộc đề nháp, áp dụng filter đúng & không phá WP-E
            MvcResult nullExamPractice = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/practice/start"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"parts\":[\"Part 5\"],\"topicId\":1,\"levelId\":1,\"limit\":10}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.questions[*].id", not(hasItem(f.qDraftOnlyId()))))
                    .andExpect(jsonPath("$.questions[*].id", hasItem(f.qSharedDraftAndPublicId())))
                    .andExpect(jsonPath("$.questions[*].id", hasItem(f.qStandaloneId())))
                    .andReturn();
            assertNoForbiddenKeysRecursively(nullExamPractice.getResponse().getContentAsString(), "DTO-08 Practice examId=null");

            // examId thuộc đề nháp -> 404
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/practice/start"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":" + f.draftExamId() + ",\"parts\":[\"Part 5\"]}"))
                    .andExpect(status().isNotFound());

            // examId công khai -> cấp practiceToken (WP-E) và nộp bài hoạt động bình thường
            MvcResult examPractice = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/practice/start"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":" + f.publicExamId() + ",\"parts\":[\"Part 7\"],\"limit\":5}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.practiceToken").isNotEmpty())
                    .andExpect(jsonPath("$.totalQuestions").value(1))
                    .andExpect(jsonPath("$.stimuli.length()").value(1))
                    .andReturn();
            String examPracticeJson = examPractice.getResponse().getContentAsString();
            assertNoForbiddenKeysRecursively(examPracticeJson, "DTO-08 Practice with examId");
            String practiceToken = JsonPath.read(examPracticeJson, "$.practiceToken");

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId": %d,
                                      "sectionMode": "PRACTICE",
                                      "selectedParts": ["Part 7"],
                                      "practiceToken": "%s",
                                      "answers": {"%d": "C"}
                                    }
                                    """.formatted(f.publicExamId(), practiceToken, f.qReadingP7Id())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalQuestions").value(1))
                    .andExpect(jsonPath("$.totalCorrect").value(1))
                    .andExpect(jsonPath("$.score").value(10.0));
        } finally {
            cleanupFixture(f);
        }
    }

    @Test
    @DisplayName("DTO-09: Kiểm tra API Contract & OpenAPI 3 schemas chứa Typed DTO tách biệt")
    void testApiContractAndOpenApiTypedSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.LearnerQuestionDto").exists())
                .andExpect(jsonPath("$.components.schemas.LearnerQuestionDto.properties.correctAnswer").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.LearnerQuestionDto.properties.explanation").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.LearnerStimulusDto").exists())
                .andExpect(jsonPath("$.components.schemas.LearnerStimulusDto.properties.transcriptEn").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.LearnerDocumentDto").exists())
                .andExpect(jsonPath("$.components.schemas.LearnerDocumentDto.properties.translationVi").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.AdminQuestionDto").exists())
                .andExpect(jsonPath("$.components.schemas.ReviewQuestionDto").exists())
                .andExpect(jsonPath("$.components.schemas.ReviewStimulusDto").exists())
                .andExpect(jsonPath("$.components.schemas.HistorySummaryDto").exists())
                .andExpect(jsonPath("$.components.schemas.ExamDetailResponse").exists())
                .andExpect(jsonPath("$.components.schemas.ExamSummaryDto").exists())
                .andExpect(jsonPath("$.components.schemas.ExamInfoResponse").exists())
                .andExpect(jsonPath("$.components.schemas.PracticeStartResponse").exists());
    }
}
