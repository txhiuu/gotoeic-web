package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MockTestExpansionSplitTest {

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
        throw new IllegalStateException("Khong tim thay file repo: " + relPath);
    }

    @Test
    @DisplayName("EXP-01: Split Mock 01 & Seed Mock 02 idempotent, giữ nguyên lịch sử thi và đủ 73 media files thật")
    void testSplitAndMockTest02SqlIdempotencyAndRealMediaAssets() throws Exception {
        Path mt01Sql = resolveRepoFile("database/seed/MockTest01_Full4Skills.sql");
        Path splitSql = resolveRepoFile("database/seed/MockTest01_Split_LR_SW.sql");
        Path mt02Sql = resolveRepoFile("database/seed/MockTest02_LR_SW.sql");

        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:mt_expansion_isolated;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        try (Connection conn = ds.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("schema.sql"));
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("data.sql"));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt01Sql));

            // Giả lập lịch sử thi trước khi tách đề gốc GOTOEIC_MOCK_TEST_01
            Integer origMt01Id = jdbc.queryForObject(
                    "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'", Integer.class);
            assertNotNull(origMt01Id);
            jdbc.update(
                    "INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, exam_type, status) VALUES (2, ?, 850.0, 180, 200, 'MOCK', 'SUBMITTED')",
                    origMt01Id
            );

            // Chạy lần 1
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(splitSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt02Sql));
            int qRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class);
            int sRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM stimuli", Integer.class);
            int mRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM media_assets", Integer.class);
            int eqRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class);
            int esRun1 = jdbc.queryForObject("SELECT COUNT(*) FROM exam_sections", Integer.class);

            // Chạy lần 2 -> kiểm tra idempotency
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(splitSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt02Sql));
            assertEquals(qRun1, jdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class));
            assertEquals(sRun1, jdbc.queryForObject("SELECT COUNT(*) FROM stimuli", Integer.class));
            assertEquals(mRun1, jdbc.queryForObject("SELECT COUNT(*) FROM media_assets", Integer.class));
            assertEquals(eqRun1, jdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class));
            assertEquals(esRun1, jdbc.queryForObject("SELECT COUNT(*) FROM exam_sections", Integer.class));

            // Đề gốc lưu trữ ẩn is_public = FALSE, giữ 219 liên kết câu hỏi và giữ nguyên lịch sử thi
            Boolean origPublic = jdbc.queryForObject(
                    "SELECT is_public FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'", Boolean.class);
            assertEquals(Boolean.FALSE, origPublic);
            assertEquals(219, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ?", Integer.class, origMt01Id));
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = 2 AND exam_id = ? AND score = 850.0",
                    Integer.class, origMt01Id));

            // 4 đề mới đều tạo ở trạng thái nháp (is_public = FALSE) với đúng số câu và section
            for (String code : List.of(
                    "GOTOEIC_MOCK_TEST_01_LR",
                    "GOTOEIC_MOCK_TEST_01_SW",
                    "GOTOEIC_MOCK_TEST_02_LR",
                    "GOTOEIC_MOCK_TEST_02_SW")) {
                Map<String, Object> row = jdbc.queryForMap(
                        "SELECT id, is_public FROM exams WHERE exam_code = ?", code);
                assertEquals(Boolean.FALSE, row.get("is_public"), code + " phải mặc định is_public=FALSE");
                int examId = ((Number) row.get("id")).intValue();
                assertEquals(2, jdbc.queryForObject(
                        "SELECT COUNT(*) FROM exam_sections WHERE exam_id = ?", Integer.class, examId), code);
                int expectedCount = code.endsWith("_LR") ? 200 : 19;
                assertEquals(expectedCount, jdbc.queryForObject(
                        "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ?", Integer.class, examId), code);
            }

            // Kiểm tra số lượng câu hỏi, stimulus, media thật của Mock Test 02
            assertEquals(219, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT02_%'", Integer.class));
            assertEquals(42, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT02_%'", Integer.class));
            assertEquals(73, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT02_%'", Integer.class));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT02_%' AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL)",
                    Integer.class));

            // Không trùng nội dung câu hỏi ngoài Part 1 trong Mock Test 02
            Integer mt02NonP1Total = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT02_%' AND part <> 'Part 1'", Integer.class);
            Integer mt02NonP1Distinct = jdbc.queryForObject(
                    "SELECT COUNT(DISTINCT LOWER(TRIM(content))) FROM questions WHERE question_code LIKE 'MT02_%' AND part <> 'Part 1'", Integer.class);
            assertEquals(mt02NonP1Total, mt02NonP1Distinct);

            // Kiểm tra mọi asset ảnh JPEG & audio MP3 của Mock 02 tồn tại thật trên đĩa và không rỗng
            List<Map<String, Object>> mt02Assets = jdbc.queryForList(
                    "SELECT asset_code, media_type, file_path FROM media_assets WHERE asset_code LIKE 'MT02_%'");
            assertEquals(73, mt02Assets.size());
            for (Map<String, Object> asset : mt02Assets) {
                String webPath = String.valueOf(asset.get("file_path"));
                String rel = webPath.startsWith("/") ? webPath.substring(1) : webPath;
                Path diskFile = resolveRepoFile("frontend/public/" + rel);
                assertTrue(Files.exists(diskFile), "Thieu file media that: " + diskFile);
                long size = Files.size(diskFile);
                assertTrue(size > 5000, "File media qua nho: " + diskFile + " (" + size + " bytes)");
                byte[] head = Files.readAllBytes(diskFile);
                if ("IMAGE".equals(asset.get("media_type"))) {
                    assertEquals((byte) 0xFF, head[0], "JPEG header byte 0 sai: " + diskFile);
                    assertEquals((byte) 0xD8, head[1], "JPEG header byte 1 sai: " + diskFile);
                    assertEquals((byte) 0xFF, head[2], "JPEG header byte 2 sai: " + diskFile);
                } else if ("AUDIO".equals(asset.get("media_type"))) {
                    boolean id3 = head[0] == 0x49 && head[1] == 0x44 && head[2] == 0x33;
                    boolean mpeg = head[0] == (byte) 0xFF && (head[1] & 0xE0) == 0xE0;
                    assertTrue(id3 || mpeg, "MP3 header khong hop le: " + diskFile);
                }
            }
        }
    }

    @Test
    @DisplayName("EXP-02: API Admin công khai đề LR/SW sau khi tách, học viên xem danh sách, ẩn đáp án đúng trước khi nộp và nộp bài lưu lịch sử")
    void testApiAdminPublishLearnerVisibilityAndSubmissionFlow() throws Exception {
        Path mt01Sql = resolveRepoFile("database/seed/MockTest01_Full4Skills.sql");
        Path splitSql = resolveRepoFile("database/seed/MockTest01_Split_LR_SW.sql");
        Path mt02Sql = resolveRepoFile("database/seed/MockTest02_LR_SW.sql");

        try (Connection conn = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt01Sql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(splitSql));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(mt02Sql));
        }

        Integer mt01OrigId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'", Integer.class);
        Integer mt01LrId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01_LR'", Integer.class);
        Integer mt02LrId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_02_LR'", Integer.class);
        Integer mt02SwId = jdbcTemplate.queryForObject(
                "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_02_SW'", Integer.class);
        assertNotNull(mt01OrigId);
        assertNotNull(mt01LrId);
        assertNotNull(mt02LrId);
        assertNotNull(mt02SwId);

        // Chưa công khai -> học viên không thấy 4 đề mới và đề gốc đã ẩn
        mockMvc.perform(get("/api/exams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_01"))))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_01_LR"))))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_02_LR"))))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_02_SW"))));

        // Admin tự bật công khai qua API (PATCH /api/admin/exams/{id}/visibility)
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");
        for (Integer id : List.of(mt01LrId, mt02LrId, mt02SwId)) {
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/" + id + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isPublic\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.isPublic").value(true));
        }

        // Người học thấy các đề đã công khai nhưng không thấy đề gốc ẩn
        mockMvc.perform(get("/api/exams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_01"))))
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_01_LR")))
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_02_LR")))
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_02_SW")));

        // Lọc theo skill lr / sw hoạt động chính xác cho đề tách & đề mới
        mockMvc.perform(get("/api/exams").param("skill", "lr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_01_LR")))
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_02_LR")))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_02_SW"))));

        mockMvc.perform(get("/api/exams").param("skill", "sw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].examCode", hasItem("GOTOEIC_MOCK_TEST_02_SW")))
                .andExpect(jsonPath("$[*].examCode", not(hasItem("GOTOEIC_MOCK_TEST_02_LR"))));

        // Kiểm tra bảo mật đáp án & đủ 2 section khi lấy đề MT02_LR chưa nộp bài
        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
        mockMvc.perform(get("/api/exams/" + mt02LrId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections.length()").value(2))
                .andExpect(jsonPath("$.questions.length()").value(200));

        MvcResult infoRes = mockMvc.perform(get("/api/exam/info/" + mt02LrId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuestions").value(200))
                .andReturn();

        String infoJson = infoRes.getResponse().getContentAsString();
        List<Object> leakedAnswers = JsonPath.read(infoJson, "$.questions[*].correctAnswer");
        for (Object ans : leakedAnswers) {
            assertNull(ans, "API /api/exam/info khong duoc tra dap an dung truoc khi nop bai");
        }

        // Lấy id và đáp án thật 1 câu từ DB để xác minh nộp bài MT02_LR thành công
        Map<String, Object> firstQ = jdbcTemplate.queryForMap(
                "SELECT id, correct_answer FROM questions WHERE question_code = 'MT02_P1_Q01'");
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maBaiLam\":" + mt02LrId + ",\"dsDapAnDaChon\":{\"" + firstQ.get("id") + "\":\"" + firstQ.get("correct_answer") + "\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalCorrect").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(200));
    }
}
