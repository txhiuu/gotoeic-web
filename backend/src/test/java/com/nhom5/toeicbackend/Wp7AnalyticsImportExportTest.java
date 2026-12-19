package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import com.nhom5.toeicbackend.service.AdminExcelImportService;
import com.nhom5.toeicbackend.service.SpreadsheetSafetyUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class Wp7AnalyticsImportExportTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession loginAs(String email, String password) throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, email, password);
    }

    private MockMultipartHttpServletRequestBuilder withCsrfMultipart(
            MockHttpSession session,
            MockMultipartHttpServletRequestBuilder builder) throws Exception {
        String token = CsrfTestSupport.fetchToken(mockMvc, session);
        return (MockMultipartHttpServletRequestBuilder) builder.session(session).header(CsrfTestSupport.CSRF_HEADER, token);
    }

    private long countTmpImportFiles() throws Exception {
        Path dir = Paths.get("uploads", "tmp-import").toAbsolutePath().normalize();
        if (!Files.exists(dir)) return 0L;
        try (var stream = Files.list(dir)) {
            return stream.filter(Files::isRegularFile).count();
        }
    }

    private byte[] buildWorkbook(List<List<String>> stimuliRows, List<List<String>> questionRows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sSheet = wb.createSheet("Stimuli");
            Row sh = sSheet.createRow(0);
            for (int i = 0; i < AdminExcelImportService.STIMULUS_COLUMNS.size(); i++) {
                sh.createCell(i).setCellValue(AdminExcelImportService.STIMULUS_COLUMNS.get(i));
            }
            for (int r = 0; r < stimuliRows.size(); r++) {
                Row row = sSheet.createRow(r + 1);
                List<String> vals = stimuliRows.get(r);
                for (int c = 0; c < vals.size(); c++) {
                    row.createCell(c).setCellValue(vals.get(c) != null ? vals.get(c) : "");
                }
            }

            Sheet qSheet = wb.createSheet("Questions");
            Row qh = qSheet.createRow(0);
            for (int i = 0; i < AdminExcelImportService.QUESTION_COLUMNS.size(); i++) {
                qh.createCell(i).setCellValue(AdminExcelImportService.QUESTION_COLUMNS.get(i));
            }
            for (int r = 0; r < questionRows.size(); r++) {
                Row row = qSheet.createRow(r + 1);
                List<String> vals = questionRows.get(r);
                for (int c = 0; c < vals.size(); c++) {
                    row.createCell(c).setCellValue(vals.get(c) != null ? vals.get(c) : "");
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private List<String> blankQuestionRow() {
        return new java.util.ArrayList<>(java.util.Collections.nCopies(AdminExcelImportService.QUESTION_COLUMNS.size(), ""));
    }

    private void setQCol(List<String> row, String colName, String value) {
        int idx = AdminExcelImportService.QUESTION_COLUMNS.indexOf(colName);
        assertTrue(idx >= 0, "Unknown question column: " + colName);
        row.set(idx, value);
    }

    // ==================== WP-7.1 ANALYTICS TESTS (SCENARIOS 1-9) ====================

    @Test
    @DisplayName("WP-7.1 Auth: Guest & STUDENT bị chặn 403 trên tất cả /api/admin/analytics/**, ADMIN nhận 200")
    void testAnalyticsAuthorization() throws Exception {
        List<String> paths = List.of(
                "/api/admin/analytics/summary",
                "/api/admin/analytics/questions",
                "/api/admin/analytics/exams",
                "/api/admin/analytics/performance"
        );
        for (String p : paths) {
            mockMvc.perform(get(p)).andExpect(status().isForbidden());
        }

        MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
        for (String p : paths) {
            mockMvc.perform(get(p).session(studentSession)).andExpect(status().isForbidden());
        }

        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        for (String p : paths) {
            mockMvc.perform(get(p).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    @Test
    @DisplayName("WP-7.1 Accuracy: Tách riêng MCQ 0-10 vs L/R 5-495 vs S&W, không nhân đôi đếm khi join details")
    void testAnalyticsSqlAccuracyAndScoreSeparation() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        Integer spkQId = null;
        Integer mcqResultId = null;
        Integer spkResultId = null;

        try {
            MvcResult beforeRes = mockMvc.perform(get("/api/admin/analytics/summary?preset=ALL")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andReturn();
            int beforeMcqSamples = ((Number) JsonPath.read(beforeRes.getResponse().getContentAsString(),
                    "$.performance.mcqScoreStats.sampleSize")).intValue();

            // Tạo 1 câu Speaking tạm + 2 exam_results (1 MCQ score 9.0 có 2 details, 1 SPEAKING placeholder score 0.0)
            jdbcTemplate.update(
                    "INSERT INTO questions (question_code, content, explanation, part, part_id, question_type) "
                            + "VALUES ('WP7_TEMP_SPK', '[Synthetic] Speak prompt', 'Sample exp', 'Speaking', 8, 'SPEAKING')"
            );
            spkQId = jdbcTemplate.queryForObject(
                    "SELECT id FROM questions WHERE question_code = 'WP7_TEMP_SPK'", Integer.class);

            jdbcTemplate.update(
                    "INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, exam_type, status, skill, listening_toeic_score, reading_toeic_score, submission_id) "
                            + "VALUES (2, 1, 9.0, 2, 2, 'MOCK', 'SUBMITTED', 'LISTENING', 410, 390, 'wp7-sub-mcq-1')"
            );
            mcqResultId = jdbcTemplate.queryForObject(
                    "SELECT id FROM exam_results WHERE submission_id = 'wp7-sub-mcq-1'", Integer.class);
            jdbcTemplate.update(
                    "INSERT INTO user_exam_details (selected_option, is_correct, questions_id, user_exam_id, is_flagged, question_type, grading_status) VALUES "
                            + "('A', 1, 1, ?, FALSE, 'MCQ', 'GRADED'), ('A', 1, 2, ?, FALSE, 'MCQ', 'GRADED')",
                    mcqResultId, mcqResultId
            );

            // Attempt thuần Speaking: backend lưu score = 0.0 nhưng không phải MCQ (is_correct IS NULL)
            jdbcTemplate.update(
                    "INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, exam_type, status, skill, submission_id) "
                            + "VALUES (2, 1, 0.0, 0, 1, 'PRACTICE', 'SUBMITTED', 'SPEAKING', 'wp7-sub-spk-1')"
            );
            spkResultId = jdbcTemplate.queryForObject(
                    "SELECT id FROM exam_results WHERE submission_id = 'wp7-sub-spk-1'", Integer.class);
            jdbcTemplate.update(
                    "INSERT INTO user_exam_details (selected_option, is_correct, questions_id, user_exam_id, is_flagged, response_text, question_type, grading_status) VALUES "
                            + "('RECORDED', NULL, ?, ?, FALSE, 'Audio ref', 'SPEAKING', 'PENDING_REVIEW')",
                    spkQId, spkResultId
            );

            long expectedUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Long.class);
            long expectedQuestions = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class);
            long expectedAttempts = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exam_results", Long.class);
            long expectedPending = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_exam_details WHERE UPPER(grading_status) = 'PENDING_REVIEW'", Long.class);

            MvcResult res = mockMvc.perform(get("/api/admin/analytics/summary?preset=ALL")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.summary.totalUsers").value(expectedUsers))
                    .andExpect(jsonPath("$.summary.totalQuestions").value(expectedQuestions))
                    .andExpect(jsonPath("$.questions.totalQuestions").value(expectedQuestions))
                    .andExpect(jsonPath("$.exams.totalAttempts").value(expectedAttempts))
                    .andExpect(jsonPath("$.performance.speakingWritingStats.pendingReviewCount").value(expectedPending))
                    .andReturn();

            String json = res.getResponse().getContentAsString();
            // Tổng breakdown bySkill phải bằng totalQuestions trong DB
            List<Number> skillCounts = JsonPath.read(json, "$.questions.bySkill[*].count");
            long sumSkills = skillCounts.stream().mapToLong(Number::longValue).sum();
            assertEquals(expectedQuestions, sumSkills, "Tổng câu hỏi theo skill phải khớp DB");

            // Speaking placeholder score=0.0 KHÔNG được tăng mcqScoreStats.sampleSize (chỉ +1 cho attempt MCQ)
            int afterMcqSamples = ((Number) JsonPath.read(json, "$.performance.mcqScoreStats.sampleSize")).intValue();
            assertEquals(beforeMcqSamples + 1, afterMcqSamples,
                    "Speaking placeholder score=0.0 không được lọt vào mẫu điểm MCQ 0-10");
            Number lScaledSamples = JsonPath.read(json, "$.performance.listeningScaledStats.sampleSize");
            assertTrue(lScaledSamples.intValue() >= 1);

            // Lọc skill=SPEAKING -> mcqScoreStats.sampleSize phải bằng 0 và avgScore = null
            mockMvc.perform(get("/api/admin/analytics/summary?preset=ALL&skill=SPEAKING")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.performance.mcqScoreStats.sampleSize").value(0))
                    .andExpect(jsonPath("$.performance.mcqScoreStats.avgScore").value(nullValue()));
        } finally {
            if (spkResultId != null) jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", spkResultId);
            if (mcqResultId != null) jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", mcqResultId);
            if (spkQId != null) jdbcTemplate.update("DELETE FROM questions WHERE id = ?", spkQId);
        }
    }

    @Test
    @DisplayName("WP-7.1 Filters: Hỗ trợ preset 7D/30D/90D/YEAR/ALL, CUSTOM rỗng trả null an toàn, param sai trả 400")
    void testAnalyticsDateFiltersAndEmptyWindow() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        for (String preset : List.of("7D", "30D", "90D", "YEAR", "ALL")) {
            mockMvc.perform(get("/api/admin/analytics/summary?preset=" + preset + "&skill=LISTENING")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.filters.preset").value(preset))
                    .andExpect(jsonPath("$.filters.skill").value("LISTENING"));
        }

        // Khoảng ngày không có dữ liệu -> trả avg/min/max null (không bịa số 0 giả) & trend rỗng
        mockMvc.perform(get("/api/admin/analytics/summary?preset=CUSTOM&startDate=1999-01-01&endDate=1999-01-05")
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exams.totalAttempts").value(0))
                .andExpect(jsonPath("$.exams.completionTrends").isEmpty())
                .andExpect(jsonPath("$.performance.mcqScoreStats.sampleSize").value(0))
                .andExpect(jsonPath("$.performance.mcqScoreStats.avgScore").value(nullValue()));

        // Đầu vào sai -> 400
        mockMvc.perform(get("/api/admin/analytics/summary?preset=CUSTOM&startDate=2026-12-10&endDate=2026-12-01")
                        .session(adminSession))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/analytics/summary?preset=BAD_PRESET").session(adminSession))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/analytics/summary?skill=BAD_SKILL").session(adminSession))
                .andExpect(status().isBadRequest());
    }

    // ==================== WP-7.2 & 7.3 SECURITY + TEMPLATE TESTS (SCENARIOS 10-11, 37-39) ====================

    @Test
    @DisplayName("WP-7.2 & 7.3 Auth/CSRF: Chặn 403 Guest/STUDENT & yêu cầu CSRF trên Import Validate/Confirm")
    void testImportExportSecurityAndTemplateDownload() throws Exception {
        // Guest & STUDENT bị chặn
        MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
        for (String getUrl : List.of(
                "/api/admin/import-export/template",
                "/api/admin/export/questions",
                "/api/admin/export/exams",
                "/api/admin/export/analytics")) {
            mockMvc.perform(get(getUrl)).andExpect(status().isForbidden());
            mockMvc.perform(get(getUrl).session(studentSession)).andExpect(status().isForbidden());
        }

        byte[] emptyXlsx = buildWorkbook(List.of(), List.of());
        MockMultipartFile sampleFile = new MockMultipartFile(
                "file", "sample.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                emptyXlsx
        );
        mockMvc.perform(withCsrfMultipart(studentSession, multipart("/api/admin/import-export/validate").file(sampleFile)))
                .andExpect(status().isForbidden());

        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        // Thiếu CSRF trên POST -> 403
        mockMvc.perform(multipart("/api/admin/import-export/validate").file(sampleFile).session(adminSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/import-export/confirm")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchToken\":\"abc\"}"))
                .andExpect(status().isForbidden());

        // Download template chuẩn 4 sheets
        MvcResult tplRes = mockMvc.perform(get("/api/admin/import-export/template").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("GoToeic_Question_Import_Template.xlsx")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(tplRes.getResponse().getContentAsByteArray()))) {
            assertNotNull(wb.getSheet("Instructions"));
            assertNotNull(wb.getSheet("Questions"));
            assertNotNull(wb.getSheet("Stimuli"));
            assertNotNull(wb.getSheet("References"));
            assertTrue(wb.getSheet("Questions").getLastRowNum() >= 3);
            assertEquals("SAMPLE_SYNTH_P5_01", wb.getSheet("Questions").getRow(1).getCell(0).getStringCellValue());
        }
    }

    // ==================== WP-7.2 IMPORT PREVIEW, ATOMIC CONFIRM & CLEANUP (SCENARIOS 12-13, 26) ====================

    @Test
    @DisplayName("WP-7.2 Happy Path: Validate Preview không ghi DB -> Confirm Transaction ghi Stimuli+Questions (MCQ/Part2/S&W) + Xóa tệp tạm")
    void testImportPreviewThenAtomicConfirmAndCleanup() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        List<String> stimRow = List.of(
                "WP7_STIM_R7", "READING", "Part 7", "PASSAGE",
                "[Synthetic] Memo about Office Green Week",
                "Employees are encouraged to switch off monitors before leaving.",
                "Nhân viên được khuyến khích tắt màn hình trước khi rời văn phòng.",
                "", "", "", "", ""
        );

        List<String> q1 = blankQuestionRow();
        setQCol(q1, "question_code", "WP7_IMP_R7_01");
        setQCol(q1, "skill", "READING");
        setQCol(q1, "part_code", "Part 7");
        setQCol(q1, "question_type", "MCQ");
        setQCol(q1, "topic_name", "Office & Business Operations");
        setQCol(q1, "level_name", "Intermediate (455-650)");
        setQCol(q1, "stimulus_code", "WP7_STIM_R7");
        setQCol(q1, "stimulus_order", "1");
        setQCol(q1, "content", "[Synthetic] What are employees asked to do?");
        setQCol(q1, "option_a", "Turn off monitors");
        setQCol(q1, "option_b", "Order new desks");
        setQCol(q1, "option_c", "Print emails");
        setQCol(q1, "option_d", "Clean windows");
        setQCol(q1, "correct_answer", "A");
        setQCol(q1, "explanation", "Đáp án A nêu đúng yêu cầu tắt màn hình.");

        List<String> q2 = blankQuestionRow();
        setQCol(q2, "question_code", "WP7_IMP_P2_01");
        setQCol(q2, "skill", "LISTENING");
        setQCol(q2, "part_code", "Part 2");
        setQCol(q2, "question_type", "MCQ");
        setQCol(q2, "content", "[Synthetic] When will the technician arrive?");
        setQCol(q2, "option_a", "At two o'clock.");
        setQCol(q2, "option_b", "In the lobby.");
        setQCol(q2, "option_c", "Yes, I checked it.");
        setQCol(q2, "option_d", "");
        setQCol(q2, "correct_answer", "A");

        List<String> q3 = blankQuestionRow();
        setQCol(q3, "question_code", "WP7_IMP_SPK_01");
        setQCol(q3, "skill", "SPEAKING");
        setQCol(q3, "part_code", "Speaking");
        setQCol(q3, "question_type", "SPEAKING");
        setQCol(q3, "content", "[Synthetic] Express your opinion on remote workdays.");
        setQCol(q3, "task_number", "11");
        setQCol(q3, "prep_seconds", "30");
        setQCol(q3, "response_seconds", "60");
        setQCol(q3, "sample_answer", "Flexible days improve work-life balance.");

        try {
            long qCountBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class);
            long stimCountBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stimuli", Long.class);

            byte[] bytes = buildWorkbook(List.of(stimRow), List.of(q1, q2, q3));
            MockMultipartFile mf = new MockMultipartFile(
                    "file", "wp7_valid.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

            // Step 1: Validate preview -> KHÔNG được ghi DB
            MvcResult valRes = mockMvc.perform(withCsrfMultipart(adminSession,
                            multipart("/api/admin/import-export/validate").file(mf).param("duplicatePolicy", "REJECT")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.validationPassed").value(true))
                    .andExpect(jsonPath("$.canConfirm").value(true))
                    .andExpect(jsonPath("$.validCount").value(3))
                    .andExpect(jsonPath("$.invalidCount").value(0))
                    .andExpect(jsonPath("$.newStimuliCount").value(1))
                    .andReturn();

            assertEquals(qCountBefore, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class));
            assertEquals(stimCountBefore, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stimuli", Long.class));

            String batchToken = JsonPath.read(valRes.getResponse().getContentAsString(), "$.batchToken");
            assertNotNull(batchToken);

            // Step 2: Confirm Import -> ghi DB đồng bộ
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/import-export/confirm"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"batchToken\":\"" + batchToken + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.importedQuestions").value(3))
                    .andExpect(jsonPath("$.importedStimuli").value(1));

            assertEquals(qCountBefore + 3, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class));
            assertEquals(stimCountBefore + 1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stimuli", Long.class));

            Map<String, Object> linkedQ = jdbcTemplate.queryForMap(
                    "SELECT q.stimulus_id, q.stimulus_order, s.stimulus_code FROM questions q JOIN stimuli s ON s.id = q.stimulus_id WHERE q.question_code = 'WP7_IMP_R7_01'");
            assertEquals("WP7_STIM_R7", linkedQ.get("STIMULUS_CODE") != null ? linkedQ.get("STIMULUS_CODE") : linkedQ.get("stimulus_code"));

            String p2OptD = jdbcTemplate.queryForObject("SELECT option_d FROM questions WHERE question_code = 'WP7_IMP_P2_01'", String.class);
            assertNull(p2OptD);

            // Tái sử dụng token một lần -> 404 và temp file đã được dọn sạch
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/import-export/confirm"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"batchToken\":\"" + batchToken + "\"}"))
                    .andExpect(status().isNotFound());
            assertEquals(0L, countTmpImportFiles(), "Tệp tạm import phải bị xóa sau khi confirm");
        } finally {
            jdbcTemplate.update("DELETE FROM questions WHERE question_code IN ('WP7_IMP_R7_01','WP7_IMP_P2_01','WP7_IMP_SPK_01')");
            jdbcTemplate.update("DELETE FROM stimuli WHERE stimulus_code = 'WP7_STIM_R7'");
        }
    }

    // ==================== WP-7.2 VALIDATION ERROR MATRIX (SCENARIOS 14-24) ====================

    @Test
    @DisplayName("WP-7.2 Validation Matrix: Chặn fake .xlsx, thiếu sheet/cột, lỗi Part-Skill/Part2/S&W/Media/Stimulus/Duplicate")
    void testImportValidationFailuresAndTempCleanup() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        // 1. Spoofed non-ZIP .xlsx & wrong extension
        MockMultipartFile fakeZip = new MockMultipartFile(
                "file", "fake.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "not a zip archive".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(withCsrfMultipart(adminSession, multipart("/api/admin/import-export/validate").file(fakeZip)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.canConfirm").value(false));

        MockMultipartFile csvExt = new MockMultipartFile(
                "file", "data.csv", "text/csv", "a,b\n1,2".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(withCsrfMultipart(adminSession, multipart("/api/admin/import-export/validate").file(csvExt)))
                .andExpect(status().isBadRequest());

        // 2. Thiếu worksheet Questions
        try (XSSFWorkbook noQ = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            noQ.createSheet("Stimuli");
            noQ.write(out);
            MockMultipartFile f = new MockMultipartFile("file", "nosheet.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
            mockMvc.perform(withCsrfMultipart(adminSession, multipart("/api/admin/import-export/validate").file(f)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].sheet").value("Questions"));
        }

        // 3. Thiếu cột bắt buộc correct_answer
        try (XSSFWorkbook noCol = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = noCol.createSheet("Stimuli");
            Row sr = s.createRow(0);
            for (int i = 0; i < AdminExcelImportService.STIMULUS_COLUMNS.size(); i++) {
                sr.createCell(i).setCellValue(AdminExcelImportService.STIMULUS_COLUMNS.get(i));
            }
            Sheet q = noCol.createSheet("Questions");
            Row qr = q.createRow(0);
            qr.createCell(0).setCellValue("question_code");
            qr.createCell(1).setCellValue("skill");
            noCol.write(out);
            MockMultipartFile f = new MockMultipartFile("file", "nocol.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
            mockMvc.perform(withCsrfMultipart(adminSession, multipart("/api/admin/import-export/validate").file(f)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[*].column", hasItem("correct_answer")));
        }

        // 4. Ma trận lỗi từng dòng (invalid skill, Part-Skill mismatch, MT01 prefix, trùng code trong file, Part 2 có option_d, S&W có option_a, stimulus & media không tồn tại)
        List<String> r2 = blankQuestionRow(); // Invalid skill + invalid media + missing stimulus
        setQCol(r2, "question_code", "WP7_ERR_01");
        setQCol(r2, "skill", "FLYING");
        setQCol(r2, "part_code", "Part 5");
        setQCol(r2, "question_type", "MCQ");
        setQCol(r2, "content", "Bad skill row");
        setQCol(qDefaults(r2), "stimulus_code", "MISSING_STIM_99");
        setQCol(r2, "audio_url", "/uploads/audio/missing_99.mp3");

        List<String> r3 = blankQuestionRow(); // Part-Skill mismatch + MT01 prefix
        setQCol(r3, "question_code", "MT01_FORBIDDEN");
        setQCol(r3, "skill", "LISTENING");
        setQCol(r3, "part_code", "Part 5");
        setQCol(r3, "question_type", "MCQ");
        setQCol(r3, "content", "Mismatch row");
        qDefaults(r3);

        List<String> r4 = blankQuestionRow(); // Part 2 có option_d
        setQCol(r4, "question_code", "WP7_ERR_01"); // Trùng ngay trong file với r2!
        setQCol(r4, "skill", "LISTENING");
        setQCol(r4, "part_code", "Part 2");
        setQCol(r4, "question_type", "MCQ");
        setQCol(r4, "content", "Part 2 bad opt D");
        qDefaults(r4);

        List<String> r5 = blankQuestionRow(); // Speaking nhưng có correct_answer + option_a
        setQCol(r5, "question_code", "WP7_ERR_SPK");
        setQCol(r5, "skill", "SPEAKING");
        setQCol(r5, "part_code", "Speaking");
        setQCol(r5, "question_type", "SPEAKING");
        setQCol(r5, "content", "Speaking bad options");
        setQCol(r5, "option_a", "A choice");
        setQCol(r5, "correct_answer", "A");

        byte[] badBook = buildWorkbook(List.of(), List.of(r2, r3, r4, r5));
        MockMultipartFile badMf = new MockMultipartFile("file", "row_errors.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", badBook);

        long countBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class);
        mockMvc.perform(withCsrfMultipart(adminSession, multipart("/api/admin/import-export/validate").file(badMf)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationPassed").value(false))
                .andExpect(jsonPath("$.canConfirm").value(false))
                .andExpect(jsonPath("$.batchToken").value(nullValue()))
                .andExpect(jsonPath("$.invalidCount").value(4))
                .andExpect(jsonPath("$.errors[*].column", hasItem("skill")))
                .andExpect(jsonPath("$.errors[*].column", hasItem("stimulus_code")))
                .andExpect(jsonPath("$.errors[*].column", hasItem("audio_url")))
                .andExpect(jsonPath("$.errors[*].column", hasItem("part_code")))
                .andExpect(jsonPath("$.errors[*].column", hasItem("option_d")))
                .andExpect(jsonPath("$.errors[*].column", hasItem("correct_answer")));

        assertEquals(countBefore, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class));
        assertEquals(0L, countTmpImportFiles(), "File lỗi không được phép để lại tệp tạm");
    }

    private List<String> qDefaults(List<String> row) {
        setQCol(row, "option_a", "A");
        setQCol(row, "option_b", "B");
        setQCol(row, "option_c", "C");
        setQCol(row, "option_d", "D");
        setQCol(row, "correct_answer", "A");
        return row;
    }

    // ==================== WP-7.2 DUPLICATE POLICY & TRANSACTION ROLLBACK (SCENARIOS 20, 25) ====================

    @Test
    @DisplayName("WP-7.2 Duplicate REJECT vs SKIP & @Transactional Rollback toàn batch khi đụng conflict lúc Confirm")
    void testDuplicatePoliciesAndTransactionalRollback() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        try {
            jdbcTemplate.update(
                    "INSERT INTO questions (question_code, content, option_a, option_b, option_c, option_d, correct_answer, part, part_id, question_type) "
                            + "VALUES ('WP7_EXIST_Q', 'Original text before import', 'A', 'B', 'C', 'D', 'A', 'Part 5', 5, 'MCQ')"
            );

            List<String> dupRow = qDefaults(blankQuestionRow());
            setQCol(dupRow, "question_code", "WP7_EXIST_Q");
            setQCol(dupRow, "skill", "READING");
            setQCol(dupRow, "part_code", "Part 5");
            setQCol(dupRow, "question_type", "MCQ");
            setQCol(dupRow, "content", "Should NOT overwrite existing");

            List<String> newRow = qDefaults(blankQuestionRow());
            setQCol(newRow, "question_code", "WP7_NEW_SKIP_Q");
            setQCol(newRow, "skill", "READING");
            setQCol(newRow, "part_code", "Part 5");
            setQCol(newRow, "question_type", "MCQ");
            setQCol(newRow, "content", "Brand new question after SKIP");

            byte[] dupBook = buildWorkbook(List.of(), List.of(dupRow, newRow));
            MockMultipartFile dupFile = new MockMultipartFile("file", "dup.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", dupBook);

            // REJECT -> chặn
            mockMvc.perform(withCsrfMultipart(adminSession,
                            multipart("/api/admin/import-export/validate").file(dupFile).param("duplicatePolicy", "REJECT")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.canConfirm").value(false))
                    .andExpect(jsonPath("$.duplicateCount").value(1));

            // SKIP -> cho phép confirm 1 câu mới, giữ nguyên câu cũ
            MvcResult skipVal = mockMvc.perform(withCsrfMultipart(adminSession,
                            multipart("/api/admin/import-export/validate").file(dupFile).param("duplicatePolicy", "SKIP")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.canConfirm").value(true))
                    .andExpect(jsonPath("$.skippedCount").value(1))
                    .andExpect(jsonPath("$.validCount").value(1))
                    .andReturn();
            String skipToken = JsonPath.read(skipVal.getResponse().getContentAsString(), "$.batchToken");

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/import-export/confirm"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"batchToken\":\"" + skipToken + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.importedQuestions").value(1))
                    .andExpect(jsonPath("$.skippedCount").value(1));

            String originalContent = jdbcTemplate.queryForObject(
                    "SELECT content FROM questions WHERE question_code = 'WP7_EXIST_Q'", String.class);
            assertEquals("Original text before import", originalContent);

            // Transaction rollback test: Validate [WP7_RB_STIM + WP7_RB_Q1 + WP7_RB_Q2]
            List<String> rbStim = List.of("WP7_RB_STIM", "READING", "Part 7", "PASSAGE", "RB Title", "RB Body", "", "", "", "", "", "");
            List<String> rbQ1 = qDefaults(blankQuestionRow());
            setQCol(rbQ1, "question_code", "WP7_RB_Q1");
            setQCol(rbQ1, "skill", "READING");
            setQCol(rbQ1, "part_code", "Part 7");
            setQCol(rbQ1, "question_type", "MCQ");
            setQCol(rbQ1, "stimulus_code", "WP7_RB_STIM");
            setQCol(rbQ1, "content", "RB Question 1");

            List<String> rbQ2 = qDefaults(blankQuestionRow());
            setQCol(rbQ2, "question_code", "WP7_RB_Q2");
            setQCol(rbQ2, "skill", "READING");
            setQCol(rbQ2, "part_code", "Part 7");
            setQCol(rbQ2, "question_type", "MCQ");
            setQCol(rbQ2, "stimulus_code", "WP7_RB_STIM");
            setQCol(rbQ2, "content", "RB Question 2");

            byte[] rbBook = buildWorkbook(List.of(rbStim), List.of(rbQ1, rbQ2));
            MockMultipartFile rbFile = new MockMultipartFile("file", "rb.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", rbBook);
            MvcResult rbVal = mockMvc.perform(withCsrfMultipart(adminSession,
                            multipart("/api/admin/import-export/validate").file(rbFile)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.canConfirm").value(true))
                    .andReturn();
            String rbToken = JsonPath.read(rbVal.getResponse().getContentAsString(), "$.batchToken");

            // Bơm xung đột trùng WP7_RB_Q2 ngay trước khi Confirm
            jdbcTemplate.update(
                    "INSERT INTO questions (question_code, content, option_a, option_b, option_c, option_d, correct_answer, part, part_id, question_type) "
                            + "VALUES ('WP7_RB_Q2', 'Concurrent race conflict', 'A', 'B', 'C', 'D', 'A', 'Part 7', 7, 'MCQ')"
            );

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/import-export/confirm"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"batchToken\":\"" + rbToken + "\"}"))
                    .andExpect(status().isConflict());

            // Cả WP7_RB_STIM và WP7_RB_Q1 đều phải bị rollback toàn bộ!
            assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM stimuli WHERE stimulus_code = 'WP7_RB_STIM'", Integer.class));
            assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE question_code = 'WP7_RB_Q1'", Integer.class));
            assertEquals(0L, countTmpImportFiles());
        } finally {
            jdbcTemplate.update("DELETE FROM questions WHERE question_code IN ('WP7_EXIST_Q','WP7_NEW_SKIP_Q','WP7_RB_Q1','WP7_RB_Q2')");
            jdbcTemplate.update("DELETE FROM stimuli WHERE stimulus_code = 'WP7_RB_STIM'");
        }
    }

    // ==================== WP-7.3 EXPORT EXCEL & CSV TESTS (SCENARIOS 27-36, 40-41) ====================

    @Test
    @DisplayName("WP-7.3 Export: Câu hỏi + Stimuli không trùng, CSV BOM & chống Formula Injection, Đề thi 3 sheets & Analytics khớp API")
    void testExportsCsvFormulaSafetyAndAnalyticsSync() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        try {
            // Tạo dữ liệu chứa payload tấn công CSV Formula Injection (=, +, -, @) + 1 Stimulus dùng chung cho 2 câu
            jdbcTemplate.update(
                    "INSERT INTO stimuli (stimulus_code, part_id, skill, stimulus_type, title, content_text) "
                            + "VALUES ('WP7_EXP_STIM', 7, 'READING', 'PASSAGE', 'WP7 Stimulus Title', 'Shared passage body')"
            );
            Integer stimId = jdbcTemplate.queryForObject(
                    "SELECT id FROM stimuli WHERE stimulus_code = 'WP7_EXP_STIM'", Integer.class);
            jdbcTemplate.update(
                    "INSERT INTO questions (question_code, content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, stimulus_id, stimulus_order) VALUES "
                            + "('WP7_CSV_INJ_1', '=cmd|'' /C calc''!A0', '+1+1', '-2+3', '@SUM(1+1)', 'safe', 'A', 'Exp 1', 'Part 7', 7, 'MCQ', ?, 1),"
                            + "('WP7_CSV_INJ_2', 'Normal question sharing WP7_EXP_STIM', 'Opt A', 'Opt B', 'Opt C', 'Opt D', 'B', 'Exp 2', 'Part 7', 7, 'MCQ', ?, 2)",
                    stimId, stimId
            );

            // 1. Export Questions .xlsx với bộ lọc -> 2 sheets (Questions=2 rows, Stimuli=1 deduplicated row)
            MvcResult qXlsx = mockMvc.perform(get("/api/admin/export/questions?format=xlsx&search=WP7_EXP_STIM")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", containsString("gotoeic_questions_export.xlsx")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andReturn();
            // Lọc bằng search=WP7_CSV_INJ để ra đúng 2 câu gắn cùng WP7_EXP_STIM
            MvcResult qXlsx2 = mockMvc.perform(get("/api/admin/export/questions?format=xlsx&search=WP7_CSV_INJ")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andReturn();
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(qXlsx2.getResponse().getContentAsByteArray()))) {
                assertEquals(2, wb.getSheet("Questions").getLastRowNum());
                assertEquals(1, wb.getSheet("Stimuli").getLastRowNum(), "Sheet Stimuli chỉ chứa 1 dòng không lặp lại");
            }

            // 2. Export Questions .csv -> UTF-8 BOM + vô hiệu hóa Formula Injection (=, +, -, @)
            MvcResult qCsv = mockMvc.perform(get("/api/admin/export/questions?format=csv&search=WP7_CSV_INJ")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", containsString("gotoeic_questions_export.csv")))
                    .andReturn();
            byte[] csvBytes = qCsv.getResponse().getContentAsByteArray();
            assertEquals((byte) 0xEF, csvBytes[0]);
            assertEquals((byte) 0xBB, csvBytes[1]);
            assertEquals((byte) 0xBF, csvBytes[2]);
            String csvText = new String(csvBytes, 3, csvBytes.length - 3, StandardCharsets.UTF_8);
            assertTrue(csvText.contains("'=cmd"), "Phải chèn dấu nháy đơn vô hiệu hóa công thức '='");
            assertTrue(csvText.contains("'+1+1"), "Phải chèn dấu nháy đơn vô hiệu hóa '+'");
            assertTrue(csvText.contains("'-2+3"), "Phải chèn dấu nháy đơn vô hiệu hóa '-'");
            assertTrue(csvText.contains("'@SUM(1+1)"), "Phải chèn dấu nháy đơn vô hiệu hóa '@'");
            assertFalse(csvText.contains(",=cmd"), "Không được chứa cell bắt đầu bằng =cmd chưa escape");

            // Verify SpreadsheetSafetyUtil edge case with leading whitespace before '='
            assertEquals("'  =1+1", SpreadsheetSafetyUtil.escapeCsvCell("  =1+1"));
            assertTrue(SpreadsheetSafetyUtil.escapeCsvCell(" =1+1").startsWith("'"));

            // 3. Export Exams .xlsx & .csv
            MvcResult exXlsx = mockMvc.perform(get("/api/admin/export/exams?format=xlsx").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", containsString("gotoeic_exams_export.xlsx")))
                    .andReturn();
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(exXlsx.getResponse().getContentAsByteArray()))) {
                assertNotNull(wb.getSheet("Exams"));
                assertNotNull(wb.getSheet("Exam_Sections"));
                assertNotNull(wb.getSheet("Exam_Questions"));
                assertTrue(wb.getSheet("Exams").getLastRowNum() >= 1);
            }
            mockMvc.perform(get("/api/admin/export/exams?format=csv").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", containsString("gotoeic_exams_export.csv")));

            // 4. Export Analytics .xlsx & .csv khớp số liệu AdminAnalyticsService & không lộ credentials
            MvcResult apiSummary = mockMvc.perform(get("/api/admin/analytics/summary?preset=ALL").session(adminSession))
                    .andExpect(status().isOk())
                    .andReturn();
            Number apiTotalQ = JsonPath.read(apiSummary.getResponse().getContentAsString(), "$.summary.totalQuestions");

            MvcResult anXlsx = mockMvc.perform(get("/api/admin/export/analytics?format=xlsx&preset=ALL").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", containsString("gotoeic_analytics_report.xlsx")))
                    .andReturn();
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(anXlsx.getResponse().getContentAsByteArray()))) {
                Sheet sumSheet = wb.getSheet("Summary_KPIs");
                assertNotNull(sumSheet);
                assertNotNull(wb.getSheet("Question_Distribution"));
                assertNotNull(wb.getSheet("Exam_Activity"));
                assertNotNull(wb.getSheet("Score_Distribution"));
                assertNotNull(wb.getSheet("Completion_Trends"));

                boolean foundMatchingQuestions = false;
                for (Row r : sumSheet) {
                    if (r.getCell(0) != null && "Total Questions".equals(r.getCell(0).getStringCellValue())) {
                        assertEquals(String.valueOf(apiTotalQ.longValue()), r.getCell(1).getStringCellValue());
                        foundMatchingQuestions = true;
                    }
                }
                assertTrue(foundMatchingQuestions, "Tổng câu hỏi trong Export Analytics phải khớp 1:1 với API summary");
            }

            MvcResult anCsv = mockMvc.perform(get("/api/admin/export/analytics?format=csv&preset=ALL").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", containsString("gotoeic_analytics_report.csv")))
                    .andReturn();
            String anCsvText = new String(anCsv.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
            assertTrue(anCsvText.contains("SUMMARY_KPI,Total Questions,," + apiTotalQ.longValue()));
            assertFalse(anCsvText.toLowerCase().contains("matkhau_rieng"));
            assertFalse(anCsvText.toLowerCase().contains("reset_token"));
        } finally {
            jdbcTemplate.update("DELETE FROM questions WHERE question_code IN ('WP7_CSV_INJ_1','WP7_CSV_INJ_2')");
            jdbcTemplate.update("DELETE FROM stimuli WHERE stimulus_code = 'WP7_EXP_STIM'");
        }
    }
}
