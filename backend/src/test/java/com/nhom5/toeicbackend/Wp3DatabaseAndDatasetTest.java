package com.nhom5.toeicbackend;

import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.ExamResultDAO;
import com.nhom5.toeicbackend.dao.LevelDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.TopicDAO;
import com.nhom5.toeicbackend.model.ExamResult;
import com.nhom5.toeicbackend.model.ExamResultDetail;
import com.nhom5.toeicbackend.model.Question;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử WP-3 (Schema, Bảo toàn dữ liệu, Concurrency, DB Idempotency & Bộ dữ liệu 56 câu TOEIC 4 kỹ năng trên H2).
 * Lưu ý: kiểm thử thực tế trên PostgreSQL được tách qua scripts/run_wp3_postgres_migration.ps1.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp3DatabaseAndDatasetTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PartDAO partDAO;

    @Autowired
    private TopicDAO topicDAO;

    @Autowired
    private LevelDAO levelDAO;

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private ExamResultDAO examResultDAO;

    private MockHttpSession loginAs(String email, String password) throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, email, password);
    }

    @Test
    @DisplayName("WP3-01: Chống brute-force xử lý đồng thời nhiều request sai cùng lúc mà không mất bộ đếm")
    void testConcurrentBruteForceLockout() throws Exception {
        String email = "wp3_conc_" + System.nanoTime() + "@gmail.com";
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"ConcPass1\",\"fullName\":\"Conc User\"}"))
                .andExpect(status().isOk());

        try {
            int threads = 5;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();

            for (int i = 0; i < threads; i++) {
                final int idx = i;
                Callable<Integer> task = () -> {
                    CsrfTestSupport.CsrfSession anon = CsrfTestSupport.startAnonymousSession(mockMvc);
                    ready.countDown();
                    start.await();
                    return mockMvc.perform(post("/api/auth/login")
                                    .session(anon.session())
                                    .header(CsrfTestSupport.CSRF_HEADER, anon.token())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"email\":\"" + email + "\",\"password\":\"wrong_" + idx + "\"}"))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
            pool.shutdown();

            long count429 = statuses.stream().filter(s -> s == 429).count();
            assertTrue(count429 >= 1, "Khi 5 request sai mật khẩu chạy đồng thời phải có ít nhất 1 response 429 khóa tạm, thực tế: " + statuses);
            Integer failedAttempts = jdbcTemplate.queryForObject(
                    "SELECT failed_attempts FROM login_attempts WHERE email = ?", Integer.class, email);
            assertNotNull(failedAttempts);
            assertEquals(3, failedAttempts, "Bộ đếm trong DB phải dừng ở ngưỡng 3 không bị mất update");
        } finally {
            jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
            jdbcTemplate.update("DELETE FROM users WHERE email = ?", email);
        }
    }

    @Test
    @DisplayName("WP3-02: submissionId idempotent ở tầng Database (exam_results.submission_id + ExamResultDAO)")
    void testSubmissionIdDbPersistenceAndDeduplication() throws Exception {
        MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
        String submissionId = "wp3_db_sub_" + System.nanoTime();
        String payload = "{\"examId\":1,\"answers\":{\"1\":\"A\",\"2\":\"A\"},\"submissionId\":\"" + submissionId + "\"}";

        int before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class);

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCorrect").value(2));

        var savedOpt = examResultDAO.findBySubmissionId(2, 1, submissionId);
        assertTrue(savedOpt.isPresent(), "submission_id phải được lưu xuống bảng exam_results");
        ExamResult saved = savedOpt.get();
        List<ExamResultDetail> details = examResultDAO.findDetailsByResultId(saved.getId());
        assertEquals(2, details.size());

        // Gửi lặp lại submissionId -> vẫn đọc từ DB và không tăng bản ghi
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exam/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicateIgnored").value(true))
                .andExpect(jsonPath("$.resultId").value(saved.getId()));

        int after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class);
        assertEquals(before + 1, after);
    }

    @Test
    @DisplayName("WP3-03: Chặn xóa đề thi và câu hỏi đã có lịch sử làm bài (409 Conflict + bảo toàn dữ liệu cũ)")
    void testProtectHistoryFromCascadeDelete() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        // Đề 1 và câu 1, 2 đã có lượt thi trong exam_results / user_exam_details
        assertTrue(examDAO.hasExamResults(1));
        assertTrue(questionDAO.hasExamResults(1));

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/exams/1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));

        assertTrue(examDAO.findById(1).isPresent());
        assertNotNull(questionDAO.getQuestionById(1));
    }

    @Test
    @DisplayName("WP3-04: Truy vấn Parts/Topics/Levels, lọc câu hỏi và hỗ trợ Part 2 (3 đáp án) + Speaking/Writing")
    void testCategoriesFilteringAndFourSkillQuestions() throws Exception {
        assertEquals(9, partDAO.findAll().size());
        assertTrue(partDAO.findByCode("Part 2").isPresent());
        assertEquals(4, partDAO.findBySkill("LISTENING").size());
        assertTrue(topicDAO.findAll().size() >= 2);
        assertTrue(levelDAO.findAll().size() >= 2);

        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        // Thêm câu Part 2 chỉ 3 phương án (optionD null) và 1 câu Speaking
        String part2Content = "WP3 Part 2 Sample " + System.nanoTime();
        String swContent = "WP3 Speaking Sample " + System.nanoTime();
        try {
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":1,\"content\":\"" + part2Content + "\",\"optionA\":\"In Room 3B\",\"optionB\":\"Tomorrow morning\",\"optionC\":\"Yes, I did\",\"correctAnswer\":\"A\",\"part\":\"Part 2\",\"topicId\":1,\"levelId\":1}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":1,\"content\":\"" + swContent + "\",\"part\":\"Speaking\",\"questionType\":\"SPEAKING\",\"sampleAnswer\":\"Model speaking response\",\"timeNote\":\"45s\",\"keywords\":\"office, desk\",\"topicId\":1,\"levelId\":2}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            List<Question> part2Rows = questionDAO.findByFilters("Part 2", 1, 1);
            assertTrue(part2Rows.stream().anyMatch(q -> part2Content.equals(q.getContent()) && q.getOptionD() == null));

            // Lọc qua REST endpoint không làm lộ đáp án cho Guest
            mockMvc.perform(get("/api/questions").param("part", "Part 2").param("topicId", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].correctAnswer").doesNotExist());

            List<Question> swRows = questionDAO.findByFilters("Speaking", 1, 2);
            assertTrue(swRows.stream().anyMatch(q -> swContent.equals(q.getContent())
                    && "SPEAKING".equals(q.getQuestionType())
                    && q.getCorrectAnswer() == null));
        } finally {
            jdbcTemplate.update("DELETE FROM questions WHERE content IN (?, ?)", part2Content, swContent);
        }
    }

    @Test
    @DisplayName("WP3-05: Chạy database/seed/Data_TOEIC_Mau.sql 2 lần liên tiếp trên schema mới -> >= 50 câu đủ 4 kỹ năng, không trùng, ảnh thật tồn tại")
    void testSampleDatasetMigrationIdempotencyAndIntegrity() throws Exception {
        Path datasetPath = Path.of("..", "database", "seed", "Data_TOEIC_Mau.sql").normalize();
        if (!Files.exists(datasetPath)) {
            datasetPath = Path.of("database", "seed", "Data_TOEIC_Mau.sql");
        }
        assertTrue(Files.exists(datasetPath), "Phải tồn tại file database/seed/Data_TOEIC_Mau.sql");

        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:wp3_dataset_verify;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        JdbcTemplate dsJdbc = new JdbcTemplate(ds);

        try (Connection conn = ds.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("schema.sql"));
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("data.sql"));

            // Chạy lần 1 và lần 2 để xác minh idempotent
            FileSystemResource datasetRes = new FileSystemResource(datasetPath);
            ScriptUtils.executeSqlScript(conn, datasetRes);
            int totalAfterRun1 = dsJdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class);
            int linksAfterRun1 = dsJdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class);

            ScriptUtils.executeSqlScript(conn, datasetRes);
            int totalAfterRun2 = dsJdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class);
            int linksAfterRun2 = dsJdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class);

            assertTrue(totalAfterRun1 >= 50, "Bộ dữ liệu mẫu phải có ít nhất 50 câu hỏi, hiện có: " + totalAfterRun1);
            assertEquals(56, totalAfterRun1, "Tổng số câu hỏi kỳ vọng = 56 (2 starter + 44 L&R + 10 S&W)");
            assertEquals(totalAfterRun1, totalAfterRun2, "Chạy lần 2 không được tạo trùng câu hỏi");
            assertEquals(linksAfterRun1, linksAfterRun2, "Chạy lần 2 không được tạo trùng liên kết đề-câu hỏi");

            // Kiểm tra số lượng danh mục và liên kết không mồ côi
            assertEquals(9, dsJdbc.queryForObject("SELECT COUNT(*) FROM parts", Integer.class));
            assertEquals(8, dsJdbc.queryForObject("SELECT COUNT(*) FROM topics", Integer.class));
            assertEquals(4, dsJdbc.queryForObject("SELECT COUNT(*) FROM levels", Integer.class));
            assertEquals(3, dsJdbc.queryForObject("SELECT COUNT(*) FROM exams", Integer.class));
            assertEquals(0, dsJdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE part_id IS NULL OR topic_id IS NULL OR level_id IS NULL",
                    Integer.class));

            // Không có nội dung câu hỏi lặp lại
            assertEquals(totalAfterRun2, dsJdbc.queryForObject(
                    "SELECT COUNT(DISTINCT content) FROM questions", Integer.class));

            // Đủ câu hỏi thuộc 4 kỹ năng LISTENING, READING, SPEAKING, WRITING
            List<Map<String, Object>> bySkill = dsJdbc.queryForList(
                    "SELECT p.skill, COUNT(q.id) AS cnt FROM parts p JOIN questions q ON q.part_id = p.id GROUP BY p.skill");
            assertEquals(4, bySkill.size(), "Phải có đầy đủ câu hỏi cho cả 4 kỹ năng");

            // Tất cả image_url không null phải trỏ tới file SVG thật trên đĩa (frontend/public & static)
            List<String> imageUrls = dsJdbc.queryForList(
                    "SELECT DISTINCT image_url FROM questions WHERE image_url IS NOT NULL", String.class);
            assertFalse(imageUrls.isEmpty());
            for (String url : imageUrls) {
                String rel = url.startsWith("/") ? url.substring(1) : url;
                Path publicAsset = Path.of("..", "frontend", "public", rel).normalize();
                Path staticAsset = Path.of("src", "main", "resources", "static", rel).normalize();
                assertTrue(Files.exists(publicAsset), "Thiếu file ảnh public: " + publicAsset);
                assertTrue(Files.exists(staticAsset), "Thiếu file ảnh static build: " + staticAsset);
            }

            // Dữ liệu lịch sử và user gốc vẫn nguyên vẹn
            assertEquals(4, dsJdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
            assertEquals(1, dsJdbc.queryForObject("SELECT COUNT(*) FROM exam_results WHERE user_id = 2 AND exam_id = 1", Integer.class));
            assertEquals(2, dsJdbc.queryForObject("SELECT COUNT(*) FROM user_exam_details WHERE user_exam_id = 1", Integer.class));
        }
    }

    @Test
    @DisplayName("WP3-06: Mô phỏng dữ liệu pre-WP-3 có dấu (3 câu + Ms. Johnson NULL) -> đạt chuẩn 57 câu, 3 đề, 13 Part 5, không ghi đè dữ liệu Admin")
    void testPreWp3AccentedExamAndMsJohnsonRemediationPreservesExistingData() throws Exception {
        Path datasetPath = resolveRepoFile("database/seed/Data_TOEIC_Mau.sql");
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:wp3_remediation_verify;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        JdbcTemplate dsJdbc = new JdbcTemplate(ds);

        try (Connection conn = ds.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("schema.sql"));

            // Dữ liệu gốc pre-WP-3: users, 9 parts, Đề thi thử TOEIC Full Test 01 (có dấu) và 3 câu Part 5 (ID 3 thiếu topic_id/level_id)
            dsJdbc.execute("""
                INSERT INTO users (email, password, full_name, role, is_active) VALUES
                ('admin@gmail.com', '123456', 'Quan Tri Vien', 'ADMIN', TRUE),
                ('student@gmail.com', '123456', 'Nguyen Van Sinh Vien', 'STUDENT', TRUE);
                INSERT INTO parts (code, name, skill, description, default_question_count, sort_order) VALUES
                ('Part 1', 'Photographs', 'LISTENING', 'Mo ta hinh anh', 6, 1),
                ('Part 2', 'Question-Response', 'LISTENING', 'Hoi dap ngan', 25, 2),
                ('Part 3', 'Conversations', 'LISTENING', 'Hoi thoai', 39, 3),
                ('Part 4', 'Short Talks', 'LISTENING', 'Bai noi ngan', 30, 4),
                ('Part 5', 'Incomplete Sentences', 'READING', 'Dien tu vao cho trong', 30, 5),
                ('Part 6', 'Text Completion', 'READING', 'Hoan thanh doan van', 16, 6),
                ('Part 7', 'Reading Comprehension', 'READING', 'Doc hieu', 54, 7),
                ('Speaking', 'TOEIC Speaking', 'SPEAKING', 'Luyen noi', 11, 8),
                ('Writing', 'TOEIC Writing', 'WRITING', 'Luyen viet', 8, 9);
                INSERT INTO exams (title, description, duration_minutes, is_public, created_by) VALUES
                ('Đề thi thử TOEIC Full Test 01', 'De thi goc co dau truoc WP-3', 120, TRUE, 1);
                INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type) VALUES
                ('The manager requested that all employees _____ the safety training.', 'attend', 'attends', 'attending', 'attended', 'A', 'request that + S + V(bare)', 'Part 5', 5, 'MCQ'),
                ('The company will _____ a new product line next month.', 'launch', 'launching', 'launched', 'launches', 'A', 'Sau will dung V nguyen mau', 'Part 5', 5, 'MCQ'),
                ('Ms. Johnson is responsible _______ preparing the quarterly financial report.', 'for', 'of', 'to', 'with', 'A', 'be responsible for + V-ing', 'Part 5', 5, 'MCQ');
                INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (1, 1, 1), (1, 2, 2), (1, 3, 3);
                INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, exam_type, status) VALUES (2, 1, 10.0, 3, 3, 'MOCK', 'SUBMITTED');
                """);

            // Mô phỏng điều kiện mới trong gotoeic.sql: nhận diện cả có dấu và không dấu, chạy 2 lần không tạo đề trùng
            String examGuardSql = """
                INSERT INTO exams (title, description, duration_minutes, is_public)
                SELECT 'Đề thi thử TOEIC Full Test 01', 'Seed guard test', 120, TRUE
                WHERE NOT EXISTS (
                    SELECT 1 FROM exams WHERE title IN ('De thi thu TOEIC Full Test 01', 'Đề thi thử TOEIC Full Test 01')
                );
                """;
            dsJdbc.execute(examGuardSql);
            dsJdbc.execute(examGuardSql);
            assertEquals(1, dsJdbc.queryForObject("SELECT COUNT(*) FROM exams", Integer.class));

            // Chạy Data_TOEIC_Mau.sql lần 1 và lần 2
            FileSystemResource datasetRes = new FileSystemResource(datasetPath);
            ScriptUtils.executeSqlScript(conn, datasetRes);
            ScriptUtils.executeSqlScript(conn, datasetRes);

            // Kiểm tra số lượng chuẩn: 57 câu, 3 đề, 9 Parts, 8 Topics, 4 Levels, 13 câu Part 5, 57 liên kết đề-câu hỏi
            assertEquals(57, dsJdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class));
            assertEquals(57, dsJdbc.queryForObject("SELECT COUNT(DISTINCT content) FROM questions", Integer.class));
            assertEquals(3, dsJdbc.queryForObject("SELECT COUNT(*) FROM exams", Integer.class));
            assertEquals(9, dsJdbc.queryForObject("SELECT COUNT(*) FROM parts", Integer.class));
            assertEquals(8, dsJdbc.queryForObject("SELECT COUNT(*) FROM topics", Integer.class));
            assertEquals(4, dsJdbc.queryForObject("SELECT COUNT(*) FROM levels", Integer.class));
            assertEquals(13, dsJdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions q JOIN parts p ON p.id = q.part_id WHERE p.code = 'Part 5'",
                    Integer.class));
            assertEquals(57, dsJdbc.queryForObject("SELECT COUNT(*) FROM exams_questions", Integer.class));
            assertEquals(0, dsJdbc.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE part_id IS NULL OR topic_id IS NULL OR level_id IS NULL",
                    Integer.class));

            // Kiểm tra riêng câu Ms. Johnson giữ nguyên ID = 3 và nhận đúng Finance & Accounting + Intermediate (455-650)
            Map<String, Object> q3 = dsJdbc.queryForMap("""
                SELECT q.id, t.name AS topic_name, l.name AS level_name
                FROM questions q
                JOIN topics t ON t.id = q.topic_id
                JOIN levels l ON l.id = q.level_id
                WHERE q.content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
                """);
            assertEquals(3, ((Number) q3.get("id")).intValue());
            assertEquals("Finance & Accounting", q3.get("topic_name"));
            assertEquals("Intermediate (455-650)", q3.get("level_name"));

            // Giả lập Admin tự đổi Topic/Level của câu Ms. Johnson -> chạy lại Data_TOEIC_Mau.sql KHÔNG được ghi đè
            Integer customTopicId = dsJdbc.queryForObject("SELECT id FROM topics WHERE name = 'Marketing & Sales'", Integer.class);
            Integer customLevelId = dsJdbc.queryForObject("SELECT id FROM levels WHERE name = 'Advanced (855-990)'", Integer.class);
            dsJdbc.update("UPDATE questions SET topic_id = ?, level_id = ? WHERE id = 3", customTopicId, customLevelId);

            ScriptUtils.executeSqlScript(conn, datasetRes);

            Map<String, Object> q3AfterAdminEdit = dsJdbc.queryForMap("SELECT topic_id, level_id FROM questions WHERE id = 3");
            assertEquals(customTopicId, ((Number) q3AfterAdminEdit.get("topic_id")).intValue());
            assertEquals(customLevelId, ((Number) q3AfterAdminEdit.get("level_id")).intValue());
            assertEquals(1, dsJdbc.queryForObject("SELECT COUNT(*) FROM exam_results WHERE exam_id = 1", Integer.class));
        }

        // Xác minh các file SQL/PowerShell khắc phục tồn tại với đủ cơ chế bảo vệ
        String gotoeicSql = Files.readString(resolveRepoFile("database/schema/gotoeic.sql"));
        assertTrue(gotoeicSql.contains("WHERE title IN ('De thi thu TOEIC Full Test 01', 'Đề thi thử TOEIC Full Test 01')"));
        assertTrue(gotoeicSql.contains("ON CONFLICT (exam_id, question_id) DO NOTHING"));

        String cleanupSql = Files.readString(resolveRepoFile("scripts/wp3_remediate_postgres.sql"));
        assertTrue(cleanupSql.contains("BEGIN;") && cleanupSql.contains("COMMIT;"));
        assertTrue(cleanupSql.contains("RAISE EXCEPTION"));
        assertTrue(cleanupSql.contains("exam_results WHERE exam_id = v_dup_id"));
        assertTrue(Files.exists(resolveRepoFile("scripts/wp3_precheck_postgres.sql")));
    }

    private Path resolveRepoFile(String relativePath) {
        Path fromBackend = Path.of("..", relativePath).normalize();
        if (Files.exists(fromBackend)) {
            return fromBackend;
        }
        return Path.of(relativePath).normalize();
    }
}
