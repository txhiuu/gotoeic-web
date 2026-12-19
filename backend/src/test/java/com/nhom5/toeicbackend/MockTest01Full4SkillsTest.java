package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử toàn diện GoToeic – Mock Test 01 (Full 4 Skills: 219 câu hỏi + 42 Stimuli + Media + API + Security).
 * Chạy tách context (AFTER_CLASS) để không làm xáo trộn dữ liệu test 2-câu legacy của các lớp khác.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:mocktest01_db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.upload.dir=${java.io.tmpdir}/gotoeic-mock01-test-uploads"
})
class MockTest01Full4SkillsTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    private void executeMockTestSeedIdempotently() {
        Path sqlPath = Files.exists(Paths.get("../database/seed/MockTest01_Full4Skills.sql"))
                ? Paths.get("../database/seed/MockTest01_Full4Skills.sql").toAbsolutePath().normalize()
                : Paths.get("database/seed/MockTest01_Full4Skills.sql").toAbsolutePath().normalize();
        assertTrue(Files.exists(sqlPath), "Phải tồn tại file database/seed/MockTest01_Full4Skills.sql tại " + sqlPath);

        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
        populator.addScript(new FileSystemResource(sqlPath));

        // Chạy 2 lần liên tiếp để chứng minh tính idempotent
        populator.execute(dataSource);
        populator.execute(dataSource);
    }

    private Path resolveFrontendPublicDir() {
        Path p1 = Paths.get("../frontend/public").toAbsolutePath().normalize();
        if (Files.isDirectory(p1)) return p1;
        Path p2 = Paths.get("frontend/public").toAbsolutePath().normalize();
        assertTrue(Files.isDirectory(p2), "Không tìm thấy thư mục frontend/public");
        return p2;
    }

    private int seedMock01AndRegisterUserIfMissing(String email, String fullName, String password) throws Exception {
        executeMockTestSeedIdempotently();
        Integer existing = jdbcTemplate.query(
                "SELECT id FROM users WHERE LOWER(email) = LOWER(?)",
                rs -> rs.next() ? rs.getInt("id") : null,
                email
        );
        if (existing != null) {
            return existing;
        }
        String regBody = String.format(
                "{\"fullName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
                fullName, email, password
        );
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regBody))
                .andExpect(status().isOk());
        Integer created = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE LOWER(email) = LOWER(?)",
                Integer.class,
                email
        );
        assertNotNull(created);
        return created;
    }

    @Test
    void seedIdempotencyCountsStimuliAndPhysicalMediaAssets() {
        executeMockTestSeedIdempotently();

        Integer examId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'",
                Integer.class
        );
        assertNotNull(examId);

        Integer examCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'",
                Integer.class
        );
        assertEquals(1, examCount, "Seed 2 lần chỉ được tạo đúng 1 đề Mock Test 01");

        Integer sectionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_sections WHERE exam_id = ?",
                Integer.class,
                examId
        );
        assertEquals(4, sectionCount, "Phải có đúng 4 section: LISTENING, READING, SPEAKING, WRITING");

        Integer linkedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ?",
                Integer.class,
                examId
        );
        assertEquals(219, linkedCount, "GoToeic – Mock Test 01 phải có đúng 219 câu hỏi liên kết");

        // Kiểm tra phân bổ chi tiết từng Part TOEIC
        List<Map<String, Object>> breakdown = jdbcTemplate.queryForList(
                "SELECT q.part, COUNT(*) AS cnt " +
                        "FROM exams_questions eq JOIN questions q ON eq.question_id = q.id " +
                        "WHERE eq.exam_id = ? GROUP BY q.part",
                examId
        );
        Map<String, Integer> partCounts = new HashMap<>();
        for (Map<String, Object> row : breakdown) {
            partCounts.put(String.valueOf(row.get("PART") != null ? row.get("PART") : row.get("part")),
                    ((Number) (row.get("CNT") != null ? row.get("CNT") : row.get("cnt"))).intValue());
        }
        assertEquals(6, partCounts.get("Part 1"));
        assertEquals(25, partCounts.get("Part 2"));
        assertEquals(39, partCounts.get("Part 3"));
        assertEquals(30, partCounts.get("Part 4"));
        assertEquals(30, partCounts.get("Part 5"));
        assertEquals(16, partCounts.get("Part 6"));
        assertEquals(54, partCounts.get("Part 7"));
        assertEquals(11, partCounts.get("Speaking"));
        assertEquals(8, partCounts.get("Writing"));

        // Kiểm tra số Stimulus & không có câu hỏi trùng nội dung ngoài Part 1
        Integer stimuliCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT01_%'",
                Integer.class
        );
        assertEquals(42, stimuliCount, "Phải có 42 stimuli (13 Part3 + 10 Part4 + 4 Part6 + 9 P7 single + 5 P7 multi + 1 Speaking Q8-10)");

        // Kiểm tra toàn bộ 73 tệp media vật lý tồn tại trên đĩa
        List<String> filePaths = jdbcTemplate.queryForList(
                "SELECT file_path FROM media_assets WHERE asset_code LIKE 'MT01_%'",
                String.class
        );
        assertEquals(73, filePaths.size(), "Phải có 13 ảnh + 60 MP3 = 73 media_assets");
        Path publicDir = resolveFrontendPublicDir();
        for (String rel : filePaths) {
            Path diskFile = publicDir.resolve(rel.startsWith("/") ? rel.substring(1) : rel).normalize();
            assertTrue(Files.isRegularFile(diskFile), "Thiếu tệp media vật lý: " + diskFile);
            assertDoesNotThrow(() -> assertTrue(Files.size(diskFile) > 5000, "Tệp media quá nhỏ/rỗng: " + diskFile));
        }

        // Regression test cho loi VARCHAR(255): luu va doc nguyen ven noi dung > 255 ky tu (UTF-8)
        Map<String, Object> p1q1Row = jdbcTemplate.queryForMap(
                "SELECT content, explanation, explanation_detail, transcript_en, transcript_vi " +
                        "FROM questions WHERE question_code = 'MT01_P1_Q01'"
        );
        String p1q1Exp = String.valueOf(p1q1Row.get("EXPLANATION") != null ? p1q1Row.get("EXPLANATION") : p1q1Row.get("explanation"));
        assertTrue(p1q1Exp.length() > 400, "Explanation MT01_P1_Q01 phải vượt 255 ký tự không bị cắt cụt (actual=" + p1q1Exp.length() + ")");
        assertTrue(p1q1Exp.contains("adjusting a laptop screen beside a potted plant"));
        assertTrue(p1q1Exp.contains("Từ vựng:"));

        Map<String, Object> spk11Row = jdbcTemplate.queryForMap(
                "SELECT content, explanation, sample_answer FROM questions WHERE question_code = 'MT01_SPK_Q11'"
        );
        String spk11Content = String.valueOf(spk11Row.get("CONTENT") != null ? spk11Row.get("CONTENT") : spk11Row.get("content"));
        String spk11Sample = String.valueOf(spk11Row.get("SAMPLE_ANSWER") != null ? spk11Row.get("SAMPLE_ANSWER") : spk11Row.get("sample_answer"));
        assertTrue(spk11Content.length() > 255, "Content Speaking Q11 dài > 255 ký tự phải lưu đủ");
        assertTrue(spk11Sample.length() > 500, "Sample Answer Speaking Q11 (> 500 ký tự) phải lưu đầy đủ");

        Map<String, Object> wrt8Row = jdbcTemplate.queryForMap(
                "SELECT content, sample_answer FROM questions WHERE question_code = 'MT01_WRT_Q08'"
        );
        String wrt8Content = String.valueOf(wrt8Row.get("CONTENT") != null ? wrt8Row.get("CONTENT") : wrt8Row.get("content"));
        String wrt8Sample = String.valueOf(wrt8Row.get("SAMPLE_ANSWER") != null ? wrt8Row.get("SAMPLE_ANSWER") : wrt8Row.get("sample_answer"));
        assertTrue(wrt8Content.length() > 255, "Content Writing Q8 (> 255 ký tự) phải lưu đủ");
        assertTrue(wrt8Sample.length() > 1500, "Sample Answer Writing Q8 (> 1500 ký tự) phải lưu đủ");
    }

    @Test
    void examGetHidesAnswersAndMasksPart1And2BeforeSubmission() throws Exception {
        executeMockTestSeedIdempotently();
        Integer examId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'",
                Integer.class
        );

        MvcResult res = mockMvc.perform(get("/api/exams/" + examId + "?skill=LISTENING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examCode").value("GOTOEIC_MOCK_TEST_01"))
                .andExpect(jsonPath("$.sections.length()").value(4))
                .andExpect(jsonPath("$.filteredQuestionCount").value(100))
                .andExpect(jsonPath("$.questions.length()").value(100))
                .andExpect(jsonPath("$.stimuli.length()").value(23))
                .andReturn();

        String json = res.getResponse().getContentAsString();
        List<Map<String, Object>> questions = JsonPath.read(json, "$.questions");
        for (Map<String, Object> q : questions) {
            assertFalse(q.containsKey("correctAnswer"), "Không được lộ correctAnswer trước khi nộp bài");
            assertFalse(q.containsKey("explanation"), "Không được lộ explanation trước khi nộp bài");
            assertFalse(q.containsKey("transcriptEn"), "Không được lộ transcript trước khi nộp bài");
            assertFalse(q.containsKey("translationVi"), "Không được lộ translationVi trước khi nộp bài");

            String part = String.valueOf(q.get("part"));
            if ("Part 1".equals(part)) {
                assertEquals(Boolean.TRUE, q.get("hideOptionsDuringTest"));
                assertEquals("Option A", q.get("optionA"));
                assertEquals("Option B", q.get("optionB"));
                assertEquals("Option C", q.get("optionC"));
                assertEquals("Option D", q.get("optionD"));
                assertTrue(String.valueOf(q.get("imageUrl")).contains("/media/mock01/images/"));
                assertTrue(String.valueOf(q.get("audioUrl")).contains("/media/mock01/audio/"));
            } else if ("Part 2".equals(part)) {
                assertEquals(Boolean.TRUE, q.get("hideOptionsDuringTest"));
                assertEquals(Boolean.TRUE, q.get("hideContentDuringTest"));
                assertEquals("Listen to the audio and choose the best response.", q.get("content"));
                assertEquals("Option A", q.get("optionA"));
                assertEquals("Option C", q.get("optionC"));
            }
        }

        List<Map<String, Object>> stimuli = JsonPath.read(json, "$.stimuli");
        for (Map<String, Object> s : stimuli) {
            assertFalse(s.containsKey("transcriptEn"), "Stimulus an toàn không được lộ transcript");
            assertFalse(s.containsKey("translationVi"), "Stimulus an toàn không được lộ bản dịch");
        }
    }

    @Test
    void practiceCategoriesAndMultiPartStartWorkWithCsrf() throws Exception {
        executeMockTestSeedIdempotently();
        Integer examId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'",
                Integer.class
        );

        mockMvc.perform(get("/api/categories/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.parts.length()").value(9))
                .andExpect(jsonPath("$.topics.length()").value(8))
                .andExpect(jsonPath("$.levels.length()").value(4));

        String reqJson = String.format(
                "{\"examId\":%d,\"parts\":[\"Part 1\",\"Part 5\"],\"limit\":12,\"timed\":true,\"durationMinutes\":15}",
                examId
        );
        // Thiếu CSRF -> 403
        mockMvc.perform(post("/api/practice/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqJson))
                .andExpect(status().isForbidden());

        // Đủ CSRF -> 200
        MvcResult okRes = mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/practice/start"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("PRACTICE"))
                .andExpect(jsonPath("$.timed").value(true))
                .andExpect(jsonPath("$.durationMinutes").value(15))
                .andExpect(jsonPath("$.totalQuestions").value(12))
                .andReturn();

        List<String> returnedParts = JsonPath.read(okRes.getResponse().getContentAsString(), "$.questions[*].part");
        assertTrue(returnedParts.stream().allMatch(p -> "Part 1".equals(p) || "Part 5".equals(p)));
    }

    @Test
    void speakingUploadMediaAccessWritingDraftAndFourSkillSubmissionsWorkEndToEnd() throws Exception {
        String s1Email = "mock01_student1@test.local";
        String s2Email = "mock01_student2@test.local";
        int s1Id = seedMock01AndRegisterUserIfMissing(s1Email, "Mock Student One", "Secret@123");
        seedMock01AndRegisterUserIfMissing(s2Email, "Mock Student Two", "Secret@123");

        Integer examId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'",
                Integer.class
        );
        Integer spkQ3Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT01_SPK_Q03'",
                Integer.class
        );
        Integer wrtQ1Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT01_WRT_Q01'",
                Integer.class
        );
        Integer wrtQ8Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT01_WRT_Q08'",
                Integer.class
        );
        Integer p1Q1Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT01_P1_Q01'",
                Integer.class
        );
        String p1Q1Correct = jdbcTemplate.queryForObject(
                "SELECT correct_answer FROM questions WHERE id = ?",
                String.class,
                p1Q1Id
        );

        MockHttpSession s1Session = CsrfTestSupport.loginWithCsrf(mockMvc, s1Email, "Secret@123");
        MockHttpSession s2Session = CsrfTestSupport.loginWithCsrf(mockMvc, s2Email, "Secret@123");

        // 1. Upload Speaking Recording (.webm) + kiểm tra quyền sở hữu khi phát lại
        byte[] fakeAudioBytes = new byte[128];
        Arrays.fill(fakeAudioBytes, (byte) 0x1A);
        MockMultipartFile audioFile = new MockMultipartFile("file", "q3-describe.webm", "audio/webm", fakeAudioBytes);

        String attemptKey = "spk_attempt_test_01";
        String csrfToken = CsrfTestSupport.fetchToken(mockMvc, s1Session);
        MvcResult uploadRes = mockMvc.perform(multipart("/api/exam/speaking/upload-recording")
                        .file(audioFile)
                        .param("examId", String.valueOf(examId))
                        .param("questionId", String.valueOf(spkQ3Id))
                        .param("attemptKey", attemptKey)
                        .param("durationSeconds", "27")
                        .session(s1Session)
                        .header(CsrfTestSupport.CSRF_HEADER, csrfToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.durationSeconds").value(27))
                .andReturn();

        String audioUrl = JsonPath.read(uploadRes.getResponse().getContentAsString(), "$.audioUrl");
        assertTrue(audioUrl.startsWith("/api/media/recordings/"));

        // Khách chưa đăng nhập -> 401
        mockMvc.perform(get(audioUrl)).andExpect(status().isUnauthorized());
        // Học viên khác -> 403
        mockMvc.perform(get(audioUrl).session(s2Session)).andExpect(status().isForbidden());
        // Chính chủ -> 200 và khớp byte
        mockMvc.perform(get(audioUrl).session(s1Session))
                .andExpect(status().isOk())
                .andExpect(content().bytes(fakeAudioBytes));

        // 2. Lưu nháp Writing + Lưu/khôi phục Exam Draft
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, s1Session, post("/api/exam/writing/save-draft"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"examId\":%d,\"questionId\":%d,\"attemptKey\":\"wrt_attempt_01\",\"responseText\":\"The delivery courier is pushing a loaded hand truck carefully.\"}",
                                examId, wrtQ1Id
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wordCount").value(10));

        String draftKey = "FULL_TEST_LISTENING";
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, s1Session, put("/api/exam/" + examId + "/draft"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"draftKey\":\"%s\",\"skill\":\"LISTENING\",\"sectionMode\":\"FULL_TEST\",\"selectedParts\":[\"Part 1\",\"Part 2\",\"Part 3\",\"Part 4\"],\"answers\":{\"%d\":\"%s\"},\"flaggedIds\":[%d],\"currentIndex\":12,\"remainingSeconds\":2100}",
                                draftKey, p1Q1Id, p1Q1Correct, p1Q1Id
                        )))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/exam/" + examId + "/draft?draftKey=" + draftKey).session(s1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.currentIndex").value(12))
                .andExpect(jsonPath("$.remainingSeconds").value(2100))
                .andExpect(jsonPath("$.flaggedIds[0]").value(p1Q1Id));

        // 3. Nộp phần LISTENING (100 câu độc lập) -> kiểm tra scoreToeic, partBreakdown, transcript & reviewQuestions
        MvcResult listenSubmit = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, s1Session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"examId\":%d,\"userId\":%d,\"sectionMode\":\"FULL_TEST\",\"skill\":\"LISTENING\",\"draftKey\":\"%s\",\"durationSeconds\":600,\"flaggedIds\":[%d],\"dsDapAnDaChon\":{\"%d\":\"%s\"},\"submissionId\":\"sub_l_01\"}",
                                examId, s1Id, draftKey, p1Q1Id, p1Q1Id, p1Q1Correct
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.skill").value("LISTENING"))
                .andExpect(jsonPath("$.totalQuestions").value(100))
                .andExpect(jsonPath("$.totalCorrect").value(1))
                .andExpect(jsonPath("$.partBreakdown.length()").value(4))
                .andExpect(jsonPath("$.reviewQuestions.length()").value(100))
                .andExpect(jsonPath("$.reviewStimuli.length()").value(23))
                .andReturn();

        Integer listenResultId = JsonPath.read(listenSubmit.getResponse().getContentAsString(), "$.resultId");
        // Sau nộp bài, draft phải được xóa sạch và review phải chứa đáp án + explanationDetail
        mockMvc.perform(get("/api/exam/" + examId + "/draft?draftKey=" + draftKey).session(s1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(false));

        MvcResult reviewRes = mockMvc.perform(get("/api/history/" + listenResultId + "/details").session(s1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewQuestions.length()").value(100))
                .andReturn();
        List<Map<String, Object>> revQs = JsonPath.read(reviewRes.getResponse().getContentAsString(), "$.reviewQuestions");
        assertNotNull(revQs.get(0).get("correctAnswer"), "Sau nộp bài phải mở khóa correctAnswer");

        // Người khác không xem được chi tiết lịch sử của s1
        mockMvc.perform(get("/api/history/" + listenResultId + "/details").session(s2Session))
                .andExpect(status().isForbidden());

        // 4. Nộp phần SPEAKING (11 câu) -> tuyệt đối không chấm điểm giả (is_correct IS NULL)
        MvcResult spkSubmit = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, s1Session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"examId\":%d,\"userId\":%d,\"sectionMode\":\"FULL_TEST\",\"skill\":\"SPEAKING\",\"attemptKey\":\"%s\",\"durationSeconds\":900,\"dsDapAnDaChon\":{},\"submissionId\":\"sub_s_01\"}",
                                examId, s1Id, attemptKey
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gradingSummary.selfEvaluationOnly").value(true))
                .andExpect(jsonPath("$.gradingSummary.openEndedTotal").value(11))
                .andExpect(jsonPath("$.gradingSummary.openEndedSubmitted").value(1))
                .andReturn();

        Integer spkResultId = JsonPath.read(spkSubmit.getResponse().getContentAsString(), "$.resultId");
        Integer spkNullCorrectRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = ? AND is_correct IS NULL",
                Integer.class,
                spkResultId
        );
        assertEquals(11, spkNullCorrectRows, "Tất cả câu Speaking phải lưu is_correct = NULL (không chấm điểm giả)");

        // 5. Nộp phần WRITING (8 câu) -> lưu essay & wordCount chính xác
        String essayText = "Remote work offers clear productivity advantages when teams set transparent communication norms and clear milestones.";
        MvcResult wrtSubmit = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, s1Session, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"examId\":%d,\"userId\":%d,\"sectionMode\":\"FULL_TEST\",\"skill\":\"WRITING\",\"attemptKey\":\"wrt_attempt_01\",\"durationSeconds\":1500,\"writingResponses\":{\"%d\":\"The courier pushes the hand truck slowly.\",\"%d\":\"%s\"},\"dsDapAnDaChon\":{},\"submissionId\":\"sub_w_01\"}",
                                examId, s1Id, wrtQ1Id, wrtQ8Id, essayText
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gradingSummary.selfEvaluationOnly").value(true))
                .andExpect(jsonPath("$.gradingSummary.openEndedSubmitted").value(2))
                .andReturn();

        Integer wrtResultId = JsonPath.read(wrtSubmit.getResponse().getContentAsString(), "$.resultId");
        Integer savedWordCount = jdbcTemplate.queryForObject(
                "SELECT word_count FROM user_exam_details WHERE user_exam_id = ? AND questions_id = ?",
                Integer.class,
                wrtResultId, wrtQ1Id
        );
        assertEquals(7, savedWordCount);

        // Kiểm tra lọc lịch sử theo skill
        mockMvc.perform(get("/api/history?skill=SPEAKING").session(s1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.history[0].skill").value("SPEAKING"));
        assertNotNull(wrtQ8Id);
        assertFalse(essayText.isBlank());
    }

    @Test
    void mockTest01RemainsStrictlyProtectedUnderWp64AdminExamApis() throws Exception {
        executeMockTestSeedIdempotently();

        Integer examId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'",
                Integer.class
        );
        assertNotNull(examId);

        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

        // Admin đọc detail & preview hoạt động bình thường
        mockMvc.perform(get("/api/admin/exams/" + examId).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examCode").value("GOTOEIC_MOCK_TEST_01"))
                .andExpect(jsonPath("$.isProtectedMock01").value(true))
                .andExpect(jsonPath("$.questionCount").value(219));

        // Mọi thao tác sửa đổi/ẩn/sections/composition/xóa Mock Test 01 đều bị chặn 409 Conflict
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + examId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Altered Mock Test\",\"durationMinutes\":90}"))
                .andExpect(status().isConflict());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/" + examId + "/visibility"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isPublic\":false}"))
                .andExpect(status().isConflict());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + examId + "/sections"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sections\":[]}"))
                .andExpect(status().isConflict());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + examId + "/questions/order"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionIds\":[]}"))
                .andExpect(status().isConflict());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/" + examId)))
                .andExpect(status().isConflict());

        // Xác minh toàn bộ số lượng, thời lượng 120 / 4 sections (45+75+20+60) và visibility vẫn nguyên vẹn
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT duration_minutes, is_public FROM exams WHERE id = ?", examId);
        assertEquals(120, ((Number) (row.get("DURATION_MINUTES") != null ? row.get("DURATION_MINUTES") : row.get("duration_minutes"))).intValue());
        assertEquals(Boolean.TRUE, row.get("IS_PUBLIC") != null ? row.get("IS_PUBLIC") : row.get("is_public"));
        assertEquals(219, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ?", Integer.class, examId));
        assertEquals(4, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_sections WHERE exam_id = ?", Integer.class, examId));
        assertEquals(42, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT01_%'", Integer.class));
        assertEquals(73, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT01_%'", Integer.class));

        // API công khai vẫn ẩn correctAnswer/explanation trước khi nộp
        mockMvc.perform(get("/api/exams/" + examId + "?skill=READING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist())
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist());
    }
}
