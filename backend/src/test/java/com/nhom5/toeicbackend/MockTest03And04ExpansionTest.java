package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:mocktest0304_db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.upload.dir=${java.io.tmpdir}/gotoeic-mock0304-test-uploads"
})
class MockTest03And04ExpansionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Path resolveRepoFile(String relPath) {
        Path direct = Path.of(relPath).normalize();
        if (Files.exists(direct)) return direct;
        Path fromBackend = Path.of("..", relPath).normalize();
        if (Files.exists(fromBackend)) return fromBackend;
        throw new IllegalStateException("Khong tim thay file/thu muc repo: " + relPath);
    }

    private void assertValidJpegOrMp3(Path diskFile, String mediaType) throws IOException {
        assertTrue(Files.exists(diskFile), "Thieu file media that: " + diskFile);
        long size = Files.size(diskFile);
        assertTrue(size > 5000, "File media qua nho: " + diskFile + " (" + size + " bytes)");
        byte[] head = Files.readAllBytes(diskFile);
        if ("IMAGE".equals(mediaType)) {
            assertEquals((byte) 0xFF, head[0], "JPEG header byte 0 sai: " + diskFile);
            assertEquals((byte) 0xD8, head[1], "JPEG header byte 1 sai: " + diskFile);
            assertEquals((byte) 0xFF, head[2], "JPEG header byte 2 sai: " + diskFile);
        } else if ("AUDIO".equals(mediaType)) {
            boolean id3 = head[0] == 0x49 && head[1] == 0x44 && head[2] == 0x33;
            boolean mpeg = head[0] == (byte) 0xFF && (head[1] & 0xE0) == 0xE0;
            assertTrue(id3 || mpeg, "MP3 header khong hop le: " + diskFile);
        } else {
            fail("Media type khong ho tro: " + mediaType);
        }
    }

    private void assertSuiteDbIntegrity(JdbcTemplate jdbc, String prefix, String lrCode, String swCode,
                                        int expA, int expB, int expC, int expD) {
        Map<String, Object> lrRow = jdbc.queryForMap(
                "SELECT id, duration_minutes, is_public FROM exams WHERE exam_code = ?", lrCode);
        assertEquals(Boolean.FALSE, lrRow.get("is_public"), lrCode + " phai la draft");
        assertEquals(120, ((Number) lrRow.get("duration_minutes")).intValue());
        int lrId = ((Number) lrRow.get("id")).intValue();

        List<Map<String, Object>> lrSections = jdbc.queryForList(
                "SELECT skill, duration_minutes, question_count FROM exam_sections WHERE exam_id = ? ORDER BY sort_order",
                lrId);
        assertEquals(2, lrSections.size());
        assertEquals("LISTENING", lrSections.get(0).get("skill"));
        assertEquals(45, ((Number) lrSections.get(0).get("duration_minutes")).intValue());
        assertEquals(100, ((Number) lrSections.get(0).get("question_count")).intValue());
        assertEquals("READING", lrSections.get(1).get("skill"));
        assertEquals(75, ((Number) lrSections.get(1).get("duration_minutes")).intValue());
        assertEquals(100, ((Number) lrSections.get(1).get("question_count")).intValue());

        assertEquals(200, jdbc.queryForObject(
                "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ?", Integer.class, lrId));
        assertEquals(1, jdbc.queryForObject(
                "SELECT MIN(order_index) FROM exams_questions WHERE exam_id = ?", Integer.class, lrId));
        assertEquals(200, jdbc.queryForObject(
                "SELECT MAX(order_index) FROM exams_questions WHERE exam_id = ?", Integer.class, lrId));
        assertEquals(200, jdbc.queryForObject(
                "SELECT COUNT(DISTINCT order_index) FROM exams_questions WHERE exam_id = ?", Integer.class, lrId));

        Map<String, Object> swRow = jdbc.queryForMap(
                "SELECT id, duration_minutes, is_public FROM exams WHERE exam_code = ?", swCode);
        assertEquals(Boolean.FALSE, swRow.get("is_public"), swCode + " phai la draft");
        assertEquals(80, ((Number) swRow.get("duration_minutes")).intValue());
        int swId = ((Number) swRow.get("id")).intValue();

        List<Map<String, Object>> swSections = jdbc.queryForList(
                "SELECT skill, duration_minutes, question_count FROM exam_sections WHERE exam_id = ? ORDER BY sort_order",
                swId);
        assertEquals(2, swSections.size());
        assertEquals("SPEAKING", swSections.get(0).get("skill"));
        assertEquals(20, ((Number) swSections.get(0).get("duration_minutes")).intValue());
        assertEquals(11, ((Number) swSections.get(0).get("question_count")).intValue());
        assertEquals("WRITING", swSections.get(1).get("skill"));
        assertEquals(60, ((Number) swSections.get(1).get("duration_minutes")).intValue());
        assertEquals(8, ((Number) swSections.get(1).get("question_count")).intValue());

        assertEquals(19, jdbc.queryForObject(
                "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ?", Integer.class, swId));
        assertEquals(1, jdbc.queryForObject(
                "SELECT MIN(order_index) FROM exams_questions WHERE exam_id = ?", Integer.class, swId));
        assertEquals(19, jdbc.queryForObject(
                "SELECT MAX(order_index) FROM exams_questions WHERE exam_id = ?", Integer.class, swId));

        // Tong 219 cau/tasks, 42 stimuli, 73 media (13 IMAGE + 60 AUDIO), 0 missing FK
        assertEquals(219, jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ?", Integer.class, prefix + "%"));
        assertEquals(42, jdbc.queryForObject(
                "SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE ?", Integer.class, prefix + "%"));
        assertEquals(73, jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE ?", Integer.class, prefix + "%"));
        assertEquals(13, jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE ? AND media_type = 'IMAGE'",
                Integer.class, prefix + "%"));
        assertEquals(60, jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE ? AND media_type = 'AUDIO'",
                Integer.class, prefix + "%"));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL)",
                Integer.class, prefix + "%"));

        Map<String, Integer> expectedParts = new LinkedHashMap<>();
        expectedParts.put("Part 1", 6);
        expectedParts.put("Part 2", 25);
        expectedParts.put("Part 3", 39);
        expectedParts.put("Part 4", 30);
        expectedParts.put("Part 5", 30);
        expectedParts.put("Part 6", 16);
        expectedParts.put("Part 7", 54);
        expectedParts.put("Speaking", 11);
        expectedParts.put("Writing", 8);
        for (Map.Entry<String, Integer> entry : expectedParts.entrySet()) {
            assertEquals(entry.getValue(), jdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND part = ?",
                    Integer.class, prefix + "%", entry.getKey()), prefix + " " + entry.getKey());
        }

        // Phan bo dap an MCQ
        assertEquals(expA, jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND question_type = 'MCQ' AND correct_answer = 'A'",
                Integer.class, prefix + "%"));
        assertEquals(expB, jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND question_type = 'MCQ' AND correct_answer = 'B'",
                Integer.class, prefix + "%"));
        assertEquals(expC, jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND question_type = 'MCQ' AND correct_answer = 'C'",
                Integer.class, prefix + "%"));
        assertEquals(expD, jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND question_type = 'MCQ' AND correct_answer = 'D'",
                Integer.class, prefix + "%"));

        // Khong trung noi bo & khong trung cheo voi cac bo de khac (tru mau de Part 1 va Writing Q1-5)
        String filter = "part <> 'Part 1' AND content NOT LIKE 'Write ONE sentence that is based on a picture%'";
        Integer internalTotal = jdbc.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE question_code LIKE ? AND " + filter,
                Integer.class, prefix + "%");
        Integer internalDistinct = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT LOWER(TRIM(content))) FROM questions WHERE question_code LIKE ? AND " + filter,
                Integer.class, prefix + "%");
        assertEquals(internalTotal, internalDistinct, prefix + " bi trung noi bo content");

        Integer crossDups = jdbc.queryForObject(
                "SELECT COUNT(*) FROM (" +
                "SELECT LOWER(TRIM(content)) AS c FROM questions WHERE question_code LIKE ? AND " + filter + " " +
                "INTERSECT " +
                "SELECT LOWER(TRIM(content)) AS c FROM questions WHERE COALESCE(question_code, '') NOT LIKE ? AND " + filter +
                ") x",
                Integer.class, prefix + "%", prefix + "%");
        assertEquals(0, crossDups, prefix + " bi trung cheo content voi bo de khac");

        Integer crossTranscriptDups = jdbc.queryForObject(
                "SELECT COUNT(*) FROM (" +
                "SELECT LOWER(TRIM(transcript_en)) AS t FROM stimuli WHERE stimulus_code LIKE ? AND transcript_en IS NOT NULL " +
                "INTERSECT " +
                "SELECT LOWER(TRIM(transcript_en)) AS t FROM stimuli WHERE stimulus_code NOT LIKE ? AND transcript_en IS NOT NULL" +
                ") tx",
                Integer.class, prefix + "%", prefix + "%");
        assertEquals(0, crossTranscriptDups, prefix + " bi trung cheo transcript");
    }

    private void seedAllMockSuites(Connection conn) throws Exception {
        for (String rel : List.of(
                "database/seed/MockTest01_Full4Skills.sql",
                "database/seed/MockTest01_Split_LR_SW.sql",
                "database/seed/MockTest02_LR_SW.sql",
                "database/seed/MockTest03_LR.sql",
                "database/seed/MockTest03_SW.sql",
                "database/seed/MockTest04_LR_SW.sql")) {
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(resolveRepoFile(rel)));
        }
    }

    @Test
    @Order(1)
    @DisplayName("EXP0304-01: MockTest03 (LR & SW) va MockTest04 (LR & SW) idempotent, du 219 cau/42 stimuli/73 media that moi bo, 0 trung cheo MT01..MT04")
    void testMockTest03And04SqlIdempotencyIntegrityAndRealAssets() throws Exception {
        Path mt01Sql = resolveRepoFile("database/seed/MockTest01_Full4Skills.sql");
        Path splitSql = resolveRepoFile("database/seed/MockTest01_Split_LR_SW.sql");
        Path mt02Sql = resolveRepoFile("database/seed/MockTest02_LR_SW.sql");
        Path mt03LrSql = resolveRepoFile("database/seed/MockTest03_LR.sql");
        Path mt03SwSql = resolveRepoFile("database/seed/MockTest03_SW.sql");
        Path mt04Sql = resolveRepoFile("database/seed/MockTest04_LR_SW.sql");

        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:mt0304_isolated;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        try (Connection conn = ds.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("schema.sql"));
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("data.sql"));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt01Sql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(splitSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt02Sql));

            // Gia lap lich su thi truoc khi nap Mock Test 03 & 04
            Integer mt02LrId = jdbc.queryForObject(
                    "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_02_LR'", Integer.class);
            assertNotNull(mt02LrId);
            jdbc.update(
                    "INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, exam_type, status) VALUES (2, ?, 790.0, 165, 200, 'MOCK', 'SUBMITTED')",
                    mt02LrId
            );

            // Run 1
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt03LrSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt03SwSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt04Sql));

            int eRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM exams", Integer.class);
            int esRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM exam_sections", Integer.class);
            int qRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class);
            int sRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM stimuli", Integer.class);
            int mRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM media_assets", Integer.class);
            int eqRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class);

            // Run 2 -> kiem tra idempotency tuyet doi
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt03LrSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt03SwSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt04Sql));

            assertEquals(eRun1, jdbc.queryForObject("SELECT COUNT(*) FROM exams", Integer.class));
            assertEquals(esRun1, jdbc.queryForObject("SELECT COUNT(*) FROM exam_sections", Integer.class));
            assertEquals(qRun1, jdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class));
            assertEquals(sRun1, jdbc.queryForObject("SELECT COUNT(*) FROM stimuli", Integer.class));
            assertEquals(mRun1, jdbc.queryForObject("SELECT COUNT(*) FROM media_assets", Integer.class));
            assertEquals(eqRun1, jdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class));

            // Lich su cu khong bi anh huong
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = 2 AND exam_id = ? AND score = 790.0",
                    Integer.class, mt02LrId));

            // Kiem tra toan ven Mock 03 (219 cau, 42 stim, 73 media) & Mock 04 (219 cau, 42 stim, 73 media)
            assertSuiteDbIntegrity(jdbc, "MT03_", "GOTOEIC_MOCK_TEST_03_LR", "GOTOEIC_MOCK_TEST_03_SW", 50, 49, 50, 51);
            assertSuiteDbIntegrity(jdbc, "MT04_", "GOTOEIC_MOCK_TEST_04_LR", "GOTOEIC_MOCK_TEST_04_SW", 52, 47, 51, 50);

            // Kiem tra tat ca 146 file media that (73 mock03 + 73 mock04)
            List<Map<String, Object>> newAssets = jdbc.queryForList(
                    "SELECT asset_code, media_type, file_path FROM media_assets WHERE asset_code LIKE 'MT03_%' OR asset_code LIKE 'MT04_%'");
            assertEquals(146, newAssets.size());
            for (Map<String, Object> asset : newAssets) {
                String webPath = String.valueOf(asset.get("file_path"));
                String rel = webPath.startsWith("/") ? webPath.substring(1) : webPath;
                assertValidJpegOrMp3(resolveRepoFile("frontend/public/" + rel), String.valueOf(asset.get("media_type")));
            }
        }

        // Xac minh 151 file media goc van nguyen ven (73 mock01 + 73 mock02 + 5 toeic)
        try (var s1 = Files.walk(resolveRepoFile("frontend/public/media/mock01"));
             var s2 = Files.walk(resolveRepoFile("frontend/public/media/mock02"));
             var s3 = Files.walk(resolveRepoFile("frontend/public/media/toeic"))) {
            assertEquals(73, s1.filter(Files::isRegularFile).count());
            assertEquals(73, s2.filter(Files::isRegularFile).count());
            assertEquals(5, s3.filter(Files::isRegularFile).count());
        }
    }

    @Test
    @Order(3)
    @DisplayName("EXP03-02: Luong E2E Mock Test 03 LR & SW (Publish, skill=lr|sw, Anti-Leak, Media HTTP 200, Upload Recording/Draft, Submit & Review)")
    void testMockTest03LrAndSwEndToEndFlows() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            seedAllMockSuites(conn);
        }

        Integer mt03LrId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_03_LR'", Integer.class);
        Integer mt03SwId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_03_SW'", Integer.class);
        assertNotNull(mt03LrId);
        assertNotNull(mt03SwId);

        // Publish 03_LR & 03_SW bang tai khoan Admin
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
        for (Integer id : List.of(mt03LrId, mt03SwId)) {
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/" + id + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isPublic\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.isPublic").value(true));
        }

        // Loc /api/exams theo skill=lr va skill=sw tach biet hoan toan
        mockMvc.perform(get("/api/exams").param("skill", "lr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_03_LR")))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_03_SW"))));
        mockMvc.perform(get("/api/exams").param("skill", "sw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_03_SW")))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_03_LR"))));

        // Kiem tra static media HTTP 200 (bao gom cac anh CC0 & TTS moi)
        for (String staticUrl : List.of(
                "/media/mock03/images/p1_q01.jpg",
                "/media/mock03/images/spk_q04.jpg",
                "/media/mock03/images/wrt_q01.jpg",
                "/media/mock03/audio/p1_q01.mp3",
                "/media/mock03/audio/spk_q10.mp3")) {
            mockMvc.perform(get(staticUrl)).andExpect(status().isOk());
        }

        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");

        // 1) Mock Test 03 LR: Anti-leak, nop bai & Review
        mockMvc.perform(get("/api/exams/" + mt03LrId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections.length()").value(2))
                .andExpect(jsonPath("$.questions.length()").value(200))
                .andExpect(jsonPath("$.stimuli.length()").value(41));

        MvcResult infoLr = mockMvc.perform(get("/api/exam/info/" + mt03LrId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuestions").value(200))
                .andReturn();
        List<Object> leakedLr = JsonPath.read(infoLr.getResponse().getContentAsString(), "$.questions[*].correctAnswer");
        leakedLr.forEach(a -> assertNull(a, "API /api/exam/info khong duoc lo correctAnswer"));

        Map<String, Object> qP1 = jdbcTemplate.queryForMap(
                "SELECT id, correct_answer FROM questions WHERE question_code = 'MT03_P1_Q01'");
        Map<String, Object> qP5 = jdbcTemplate.queryForMap(
                "SELECT id, correct_answer FROM questions WHERE question_code = 'MT03_P5_Q01'");
        String submitLrBody = String.format(
                "{\"examId\":%d,\"sectionMode\":\"FULL_TEST\",\"submissionId\":\"sub_mt03_lr_e2e\",\"answers\":{\"%s\":\"%s\",\"%s\":\"%s\"}}",
                mt03LrId, qP1.get("id"), qP1.get("correct_answer"), qP5.get("id"), qP5.get("correct_answer"));

        MvcResult submitLrRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitLrBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalCorrect").value(2))
                .andExpect(jsonPath("$.totalQuestions").value(200))
                .andReturn();

        Integer lrResultId = JsonPath.read(submitLrRes.getResponse().getContentAsString(), "$.resultId");
        mockMvc.perform(get("/api/history/" + lrResultId + "/details").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewQuestions.length()").value(200))
                .andExpect(jsonPath("$.reviewStimuli.length()").value(41))
                .andExpect(jsonPath("$.correctAnswers['" + qP1.get("id") + "']").value(qP1.get("correct_answer")));

        // 2) Mock Test 03 SW: Load 19 tasks / 1 stimulus, Upload Speaking recording, Save Writing draft, Submit & Review
        mockMvc.perform(get("/api/exams/" + mt03SwId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections.length()").value(2))
                .andExpect(jsonPath("$.questions.length()").value(19))
                .andExpect(jsonPath("$.stimuli.length()").value(1));

        Integer spkQ1Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT03_SPK_Q01'", Integer.class);
        Integer wrtQ1Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT03_WRT_Q01'", Integer.class);
        assertNotNull(spkQ1Id);
        assertNotNull(wrtQ1Id);

        MockMultipartFile recFile = new MockMultipartFile(
                "file", "mt03_spk_q01.mp3", "audio/mpeg", "ID3-MOCK-SPEAKING-RECORDING-DATA".getBytes(StandardCharsets.UTF_8));
        String spkCsrf = CsrfTestSupport.fetchToken(mockMvc, studentSession);
        MvcResult recRes = mockMvc.perform(multipart("/api/exam/speaking/upload-recording").file(recFile)
                        .session(studentSession)
                        .header(CsrfTestSupport.CSRF_HEADER, spkCsrf)
                        .param("examId", String.valueOf(mt03SwId))
                        .param("questionId", String.valueOf(spkQ1Id))
                        .param("attemptKey", "FULL_TEST_ALL")
                        .param("durationSeconds", "18"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.audioUrl").isString())
                .andReturn();
        String uploadedAudioUrl = JsonPath.read(recRes.getResponse().getContentAsString(), "$.audioUrl");

        String draftBody = String.format(
                "{\"examId\":%d,\"questionId\":%d,\"attemptKey\":\"FULL_TEST_ALL\",\"responseText\":\"Vendors are arranging fresh vegetables on crates in front of the market tent.\"}",
                mt03SwId, wrtQ1Id);
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/writing/save-draft"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(draftBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.wordCount").value(13));

        String submitSwBody = String.format(
                "{\"examId\":%d,\"sectionMode\":\"FULL_TEST\",\"submissionId\":\"sub_mt03_sw_e2e\",\"answers\":{},\"writingResponses\":{\"%d\":\"Vendors are arranging fresh vegetables on crates in front of the market tent.\"},\"speakingResponses\":{\"%d\":{\"audioUrl\":\"%s\",\"durationSeconds\":18}}}",
                mt03SwId, wrtQ1Id, spkQ1Id, uploadedAudioUrl);

        MvcResult submitSwRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitSwBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.gradingSummary.selfEvaluationOnly").value(true))
                .andReturn();

        Integer swResultId = JsonPath.read(submitSwRes.getResponse().getContentAsString(), "$.resultId");
        MvcResult swReviewRes = mockMvc.perform(get("/api/history/" + swResultId + "/details").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewQuestions.length()").value(19))
                .andExpect(jsonPath("$.reviewStimuli.length()").value(1))
                .andReturn();
        String swReviewJson = swReviewRes.getResponse().getContentAsString();
        List<String> wrtSample = JsonPath.read(swReviewJson, "$.reviewQuestions[?(@.questionCode == 'MT03_WRT_Q01')].sampleAnswer");
        assertFalse(wrtSample.isEmpty());
        assertNotNull(wrtSample.get(0));
        assertFalse(wrtSample.get(0).isBlank());
        List<String> spkRubric = JsonPath.read(swReviewJson, "$.reviewQuestions[?(@.questionCode == 'MT03_SPK_Q01')].rubric");
        assertFalse(spkRubric.isEmpty());
        assertNotNull(spkRubric.get(0));
        assertFalse(spkRubric.get(0).isBlank());
    }

    @Test
    @Order(4)
    @DisplayName("EXP04-02: Luong E2E Mock Test 04 LR & SW (Hidden -> Publish, skill=lr|sw, Anti-Leak, Media HTTP 200, SW Recording/Writing Submit & Review)")
    void testMockTest04LrAndSwEndToEndFlows() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            seedAllMockSuites(conn);
        }

        Integer mt04LrId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_04_LR'", Integer.class);
        Integer mt04SwId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_04_SW'", Integer.class);
        assertNotNull(mt04LrId);
        assertNotNull(mt04SwId);

        // Publish 04_LR & 04_SW bang Admin (luu y trong H2 context thu tu test khac nhau van dam bao publish sach)
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
        for (Integer id : List.of(mt04LrId, mt04SwId)) {
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/" + id + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isPublic\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.isPublic").value(true));
        }

        mockMvc.perform(get("/api/exams").param("skill", "lr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_04_LR")))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_04_SW"))));
        mockMvc.perform(get("/api/exams").param("skill", "sw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_04_SW")))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_04_LR"))));

        // Kiem tra static media Mock Test 04 (AI originals + CC0 images + WinRT TTS MP3)
        for (String staticUrl : List.of(
                "/media/mock04/images/p1_q01.jpg",
                "/media/mock04/images/p1_q03.jpg",
                "/media/mock04/images/spk_q04.jpg",
                "/media/mock04/images/wrt_q05.jpg",
                "/media/mock04/audio/p1_q01.mp3",
                "/media/mock04/audio/spk_q10.mp3")) {
            mockMvc.perform(get(staticUrl)).andExpect(status().isOk());
        }

        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");

        // 1) Mock Test 04 LR
        mockMvc.perform(get("/api/exams/" + mt04LrId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections.length()").value(2))
                .andExpect(jsonPath("$.questions.length()").value(200))
                .andExpect(jsonPath("$.stimuli.length()").value(41));

        MvcResult infoLr = mockMvc.perform(get("/api/exam/info/" + mt04LrId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuestions").value(200))
                .andReturn();
        List<Object> leakedLr = JsonPath.read(infoLr.getResponse().getContentAsString(), "$.questions[*].correctAnswer");
        leakedLr.forEach(a -> assertNull(a, "API /api/exam/info khong duoc lo correctAnswer"));

        Map<String, Object> qP1 = jdbcTemplate.queryForMap(
                "SELECT id, correct_answer FROM questions WHERE question_code = 'MT04_P1_Q01'");
        Map<String, Object> qP7 = jdbcTemplate.queryForMap(
                "SELECT id, correct_answer FROM questions WHERE question_code = 'MT04_P7_S01_Q01'");
        String submitLrBody = String.format(
                "{\"examId\":%d,\"sectionMode\":\"FULL_TEST\",\"submissionId\":\"sub_mt04_lr_e2e\",\"answers\":{\"%s\":\"%s\",\"%s\":\"%s\"}}",
                mt04LrId, qP1.get("id"), qP1.get("correct_answer"), qP7.get("id"), qP7.get("correct_answer"));

        MvcResult submitLrRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitLrBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalCorrect").value(2))
                .andExpect(jsonPath("$.totalQuestions").value(200))
                .andExpect(jsonPath("$.gradingSummary.listeningCorrect").value(1))
                .andExpect(jsonPath("$.gradingSummary.readingCorrect").value(1))
                .andReturn();

        Integer lrResultId = JsonPath.read(submitLrRes.getResponse().getContentAsString(), "$.resultId");
        mockMvc.perform(get("/api/history/" + lrResultId + "/details").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewQuestions.length()").value(200))
                .andExpect(jsonPath("$.reviewStimuli.length()").value(41))
                .andExpect(jsonPath("$.correctAnswers['" + qP7.get("id") + "']").value(qP7.get("correct_answer")));

        // 2) Mock Test 04 SW
        mockMvc.perform(get("/api/exams/" + mt04SwId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections.length()").value(2))
                .andExpect(jsonPath("$.questions.length()").value(19))
                .andExpect(jsonPath("$.stimuli.length()").value(1));

        Integer spkQ11Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT04_SPK_Q11'", Integer.class);
        Integer wrtQ8Id = jdbcTemplate.queryForObject(
                "SELECT id FROM questions WHERE question_code = 'MT04_WRT_Q08'", Integer.class);
        assertNotNull(spkQ11Id);
        assertNotNull(wrtQ8Id);

        MockMultipartFile recFile = new MockMultipartFile(
                "file", "mt04_spk_q11.mp3", "audio/mpeg", "ID3-MT04-SPEAKING-RECORDING-DATA".getBytes(StandardCharsets.UTF_8));
        String spkCsrf4 = CsrfTestSupport.fetchToken(mockMvc, studentSession);
        MvcResult recRes = mockMvc.perform(multipart("/api/exam/speaking/upload-recording").file(recFile)
                        .session(studentSession)
                        .header(CsrfTestSupport.CSRF_HEADER, spkCsrf4)
                        .param("examId", String.valueOf(mt04SwId))
                        .param("questionId", String.valueOf(spkQ11Id))
                        .param("attemptKey", "FULL_TEST_ALL")
                        .param("durationSeconds", "45"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        String uploadedAudioUrl = JsonPath.read(recRes.getResponse().getContentAsString(), "$.audioUrl");

        String essay = "Clear communication between medical clinic staff and architects prevents costly hospital renovation delays.";
        String submitSwBody = String.format(
                "{\"examId\":%d,\"sectionMode\":\"FULL_TEST\",\"submissionId\":\"sub_mt04_sw_e2e\",\"answers\":{},\"writingResponses\":{\"%d\":\"%s\"},\"speakingResponses\":{\"%d\":{\"audioUrl\":\"%s\",\"durationSeconds\":45}}}",
                mt04SwId, wrtQ8Id, essay, spkQ11Id, uploadedAudioUrl);

        MvcResult submitSwRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitSwBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.gradingSummary.selfEvaluationOnly").value(true))
                .andReturn();

        Integer swResultId = JsonPath.read(submitSwRes.getResponse().getContentAsString(), "$.resultId");
        MvcResult swReviewRes4 = mockMvc.perform(get("/api/history/" + swResultId + "/details").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewQuestions.length()").value(19))
                .andExpect(jsonPath("$.reviewStimuli.length()").value(1))
                .andReturn();
        String swReviewJson4 = swReviewRes4.getResponse().getContentAsString();
        List<String> wrtSample4 = JsonPath.read(swReviewJson4, "$.reviewQuestions[?(@.questionCode == 'MT04_WRT_Q08')].sampleAnswer");
        assertFalse(wrtSample4.isEmpty());
        assertNotNull(wrtSample4.get(0));
        assertFalse(wrtSample4.get(0).isBlank());
        List<String> spkRubric4 = JsonPath.read(swReviewJson4, "$.reviewQuestions[?(@.questionCode == 'MT04_SPK_Q11')].rubric");
        assertFalse(spkRubric4.isEmpty());
        assertNotNull(spkRubric4.get(0));
        assertFalse(spkRubric4.get(0).isBlank());
    }

    @Test
    @Order(2)
    @DisplayName("EXP0304-03: Tat ca 4 de MT03/MT04 mac dinh an (404 & khong lo trong /api/exams) truoc khi Admin publish")
    void testAllFourNewExamsAreHiddenBeforePublish() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            seedAllMockSuites(conn);
        }

        for (String code : List.of(
                "GOTOEIC_MOCK_TEST_03_LR",
                "GOTOEIC_MOCK_TEST_03_SW",
                "GOTOEIC_MOCK_TEST_04_LR",
                "GOTOEIC_MOCK_TEST_04_SW")) {
            Integer id = jdbcTemplate.queryForObject("SELECT id FROM exams WHERE exam_code = ?", Integer.class, code);
            assertNotNull(id);
            mockMvc.perform(get("/api/exams"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].examCode", not(hasItem(code))));
            mockMvc.perform(get("/api/exams/" + id)).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/exam/info/" + id)).andExpect(status().isNotFound());
        }
    }
}
