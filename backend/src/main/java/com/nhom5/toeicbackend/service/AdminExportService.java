package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.ExamSectionDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.model.ExamSection;
import com.nhom5.toeicbackend.model.Stimulus;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Dịch vụ WP-7.3: Xuất Ngân hàng câu hỏi + Stimuli, Đề thi + Sections + Thứ tự câu hỏi,
 * và Báo cáo Phân tích Analytics ra .xlsx hoặc .csv an toàn (chống Formula Injection, không lộ secrets).
 */
@Service
public class AdminExportService {

    public static class ExportBadRequestException extends RuntimeException {
        private final HttpStatus status;

        public ExportBadRequestException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }

    public record ExportPayload(
            byte[] bytes,
            String contentType,
            String filename
    ) {
    }

    private final QuestionDAO questionDAO;
    private final ExamDAO examDAO;
    private final ExamSectionDAO examSectionDAO;
    private final StimulusDAO stimulusDAO;
    private final AdminAnalyticsService analyticsService;
    private final JdbcTemplate jdbcTemplate;

    public AdminExportService(
            QuestionDAO questionDAO,
            ExamDAO examDAO,
            ExamSectionDAO examSectionDAO,
            StimulusDAO stimulusDAO,
            AdminAnalyticsService analyticsService,
            JdbcTemplate jdbcTemplate) {
        this.questionDAO = questionDAO;
        this.examDAO = examDAO;
        this.examSectionDAO = examSectionDAO;
        this.stimulusDAO = stimulusDAO;
        this.analyticsService = analyticsService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public String normalizeFormat(String rawFormat) {
        if (rawFormat == null || rawFormat.isBlank()) return "xlsx";
        String f = rawFormat.trim().toLowerCase(Locale.ROOT);
        if (!"xlsx".equals(f) && !"csv".equals(f)) {
            throw new ExportBadRequestException(HttpStatus.BAD_REQUEST, "Định dạng export chỉ hỗ trợ xlsx hoặc csv.");
        }
        return f;
    }

    public ExportPayload exportQuestions(
            String formatRaw, String search, String skill, String part, Integer topicId, Integer levelId, String questionType)
            throws IOException {
        String format = normalizeFormat(formatRaw);
        String normSkill = (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill.trim()))
                ? skill.trim().toUpperCase(Locale.ROOT) : null;
        String normType = (questionType != null && !questionType.isBlank() && !"ALL".equalsIgnoreCase(questionType.trim()))
                ? questionType.trim().toUpperCase(Locale.ROOT) : null;
        String normPart = (part != null && !part.isBlank() && !"ALL".equalsIgnoreCase(part.trim()))
                ? part.trim() : null;

        long total = questionDAO.countAdminQuestions(search, normSkill, normPart, topicId, levelId, normType);
        List<Map<String, Object>> questions = total == 0
                ? List.of()
                : questionDAO.findAdminQuestionsPaged(search, normSkill, normPart, topicId, levelId, normType, (int) Math.min(total, 50000L), 0);

        // Thu thập trường riêng của question để tránh sao chép nội dung Stimulus vào từng dòng Question
        Map<Integer, Map<String, Object>> ownQuestionColumns = loadOwnTextColumnsForQuestions(questions);

        Set<Integer> stimIds = new LinkedHashSet<>();
        for (Map<String, Object> q : questions) {
            if (q.get("stimulusId") instanceof Number n) {
                stimIds.add(n.intValue());
            }
        }
        List<Stimulus> stimuli = stimIds.isEmpty() ? List.of() : stimulusDAO.findByIds(stimIds);
        Map<Integer, String> partCodeById = new HashMap<>();
        for (Map<String, Object> r : jdbcTemplate.queryForList("SELECT id, code FROM parts")) {
            Object pid = r.get("ID") != null ? r.get("ID") : r.get("id");
            Object pcode = r.get("CODE") != null ? r.get("CODE") : r.get("code");
            if (pid instanceof Number n && pcode != null) {
                partCodeById.put(n.intValue(), String.valueOf(pcode));
            }
        }

        if ("csv".equals(format)) {
            StringBuilder csv = new StringBuilder();
            List<String> csvCols = List.of(
                    "question_code", "skill", "part_code", "question_type", "topic_name", "level_name",
                    "stimulus_code", "stimulus_order", "content", "option_a", "option_b", "option_c", "option_d",
                    "correct_answer", "explanation", "explanation_detail", "translation_vi",
                    "own_passage_text", "own_audio_url", "own_image_url", "own_transcript_en", "own_transcript_vi",
                    "task_number", "prep_seconds", "response_seconds", "play_limit", "time_note",
                    "keywords", "sample_answer", "rubric"
            );
            csv.append(SpreadsheetSafetyUtil.buildCsvLine(csvCols));
            for (Map<String, Object> q : questions) {
                Map<String, Object> own = ownQuestionColumns.getOrDefault((Integer) q.get("id"), Map.of());
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of(
                        strOrEmpty(q.get("questionCode")),
                        strOrEmpty(q.get("skill")),
                        strOrEmpty(q.get("part")),
                        strOrEmpty(q.get("questionType")),
                        strOrEmpty(q.get("topicName")),
                        strOrEmpty(q.get("levelName")),
                        strOrEmpty(q.get("stimulusCode")),
                        strOrEmpty(q.get("stimulusOrder")),
                        strOrEmpty(q.get("content")),
                        strOrEmpty(q.get("optionA")),
                        strOrEmpty(q.get("optionB")),
                        strOrEmpty(q.get("optionC")),
                        strOrEmpty(q.get("optionD")),
                        strOrEmpty(q.get("correctAnswer")),
                        strOrEmpty(q.get("explanation")),
                        strOrEmpty(own.get("explanationDetail")),
                        strOrEmpty(own.get("translationVi")),
                        strOrEmpty(own.get("passageText")),
                        strOrEmpty(q.get("ownAudioUrl")),
                        strOrEmpty(q.get("ownImageUrl")),
                        strOrEmpty(own.get("transcriptEn")),
                        strOrEmpty(own.get("transcriptVi")),
                        strOrEmpty(q.get("taskNumber")),
                        strOrEmpty(q.get("prepSeconds")),
                        strOrEmpty(q.get("responseSeconds")),
                        strOrEmpty(q.get("playLimit")),
                        strOrEmpty(q.get("timeNote")),
                        strOrEmpty(q.get("keywords")),
                        strOrEmpty(own.get("sampleAnswer")),
                        strOrEmpty(own.get("rubric"))
                )));
            }
            return new ExportPayload(
                    SpreadsheetSafetyUtil.utf8WithBom(csv.toString()),
                    "text/csv; charset=UTF-8",
                    SpreadsheetSafetyUtil.sanitizeFilename("gotoeic_questions_export", "csv")
            );
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = SpreadsheetSafetyUtil.createHeaderStyle(wb);

            Sheet qSheet = wb.createSheet("Questions");
            SpreadsheetSafetyUtil.writeRow(qSheet, 0, AdminExcelImportService.QUESTION_COLUMNS, headerStyle);
            for (int i = 0; i < questions.size(); i++) {
                Map<String, Object> q = questions.get(i);
                Map<String, Object> own = ownQuestionColumns.getOrDefault((Integer) q.get("id"), Map.of());
                SpreadsheetSafetyUtil.writeRow(qSheet, i + 1, List.of(
                        strOrEmpty(q.get("questionCode")),
                        strOrEmpty(q.get("skill")),
                        strOrEmpty(q.get("part")),
                        strOrEmpty(q.get("questionType")),
                        strOrEmpty(q.get("topicName")),
                        strOrEmpty(q.get("levelName")),
                        strOrEmpty(q.get("stimulusCode")),
                        strOrEmpty(q.get("stimulusOrder")),
                        strOrEmpty(q.get("content")),
                        strOrEmpty(q.get("optionA")),
                        strOrEmpty(q.get("optionB")),
                        strOrEmpty(q.get("optionC")),
                        strOrEmpty(q.get("optionD")),
                        strOrEmpty(q.get("correctAnswer")),
                        strOrEmpty(q.get("explanation")),
                        strOrEmpty(own.get("explanationDetail")),
                        strOrEmpty(own.get("translationVi")),
                        strOrEmpty(own.get("passageText")),
                        strOrEmpty(q.get("ownAudioUrl")),
                        strOrEmpty(q.get("ownImageUrl")),
                        strOrEmpty(own.get("transcriptEn")),
                        strOrEmpty(own.get("transcriptVi")),
                        strOrEmpty(q.get("taskNumber")),
                        strOrEmpty(q.get("prepSeconds")),
                        strOrEmpty(q.get("responseSeconds")),
                        strOrEmpty(q.get("playLimit")),
                        strOrEmpty(q.get("timeNote")),
                        strOrEmpty(q.get("keywords")),
                        strOrEmpty(own.get("sampleAnswer")),
                        strOrEmpty(own.get("rubric")),
                        strOrEmpty(own.get("hideOptions")),
                        strOrEmpty(own.get("hideContent"))
                ), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(qSheet, AdminExcelImportService.QUESTION_COLUMNS.size());

            Sheet sSheet = wb.createSheet("Stimuli");
            SpreadsheetSafetyUtil.writeRow(sSheet, 0, AdminExcelImportService.STIMULUS_COLUMNS, headerStyle);
            for (int i = 0; i < stimuli.size(); i++) {
                Stimulus s = stimuli.get(i);
                SpreadsheetSafetyUtil.writeRow(sSheet, i + 1, List.of(
                        strOrEmpty(s.getStimulusCode()),
                        strOrEmpty(s.getSkill()),
                        s.getPartId() != null ? strOrEmpty(partCodeById.get(s.getPartId())) : "",
                        strOrEmpty(s.getStimulusType()),
                        strOrEmpty(s.getTitle()),
                        strOrEmpty(s.getContentText()),
                        strOrEmpty(s.getTranslationVi()),
                        strOrEmpty(s.getAudioUrl()),
                        strOrEmpty(s.getImageUrl()),
                        strOrEmpty(s.getTranscriptEn()),
                        strOrEmpty(s.getTranscriptVi()),
                        strOrEmpty(s.getDocumentsJson())
                ), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(sSheet, AdminExcelImportService.STIMULUS_COLUMNS.size());

            wb.write(out);
            return new ExportPayload(
                    out.toByteArray(),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    SpreadsheetSafetyUtil.sanitizeFilename("gotoeic_questions_export", "xlsx")
            );
        }
    }

    public ExportPayload exportExams(String formatRaw, String search, String isPublicRaw, String skillRaw) throws IOException {
        String format = normalizeFormat(formatRaw);
        Boolean isPublicFilter = null;
        if (isPublicRaw != null && !isPublicRaw.isBlank() && !"ALL".equalsIgnoreCase(isPublicRaw.trim())) {
            String v = isPublicRaw.trim().toLowerCase(Locale.ROOT);
            if ("true".equals(v)) isPublicFilter = Boolean.TRUE;
            else if ("false".equals(v)) isPublicFilter = Boolean.FALSE;
            else throw new ExportBadRequestException(HttpStatus.BAD_REQUEST, "Tham số isPublic không hợp lệ.");
        }
        String normSkill = (skillRaw != null && !skillRaw.isBlank() && !"ALL".equalsIgnoreCase(skillRaw.trim()))
                ? skillRaw.trim().toUpperCase(Locale.ROOT) : null;

        long total = examDAO.countAdminExams(search, isPublicFilter, normSkill);
        List<Map<String, Object>> exams = total == 0
                ? List.of()
                : examDAO.findAdminExamsPaged(search, isPublicFilter, normSkill, (int) Math.min(total, 5000L), 0);

        // Batch-load sections và ordered questions (tránh N+1)
        Map<Integer, String> codeByExamId = new HashMap<>();
        List<Integer> examIds = new ArrayList<>();
        for (Map<String, Object> ex : exams) {
            int exId = ((Number) ex.get("id")).intValue();
            examIds.add(exId);
            codeByExamId.put(exId, ex.get("examCode") != null ? String.valueOf(ex.get("examCode")) : "EXAM_" + exId);
        }

        List<ExamSection> allSections = new ArrayList<>();
        List<Map<String, Object>> allExamQuestions = new ArrayList<>();
        if (!examIds.isEmpty()) {
            for (Integer eid : examIds) {
                allSections.addAll(examSectionDAO.findByExamId(eid));
            }
            String inPlaceholders = String.join(",", examIds.stream().map(id -> "?").toList());
            allExamQuestions = jdbcTemplate.queryForList(
                    "SELECT eq.exam_id, eq.order_index, q.id AS question_id, q.question_code, "
                            + "COALESCE(UPPER(p.skill), q.question_type) AS resolved_skill, q.part, s.stimulus_code, q.stimulus_order "
                            + "FROM exams_questions eq "
                            + "JOIN questions q ON q.id = eq.question_id "
                            + "LEFT JOIN parts p ON p.id = q.part_id "
                            + "LEFT JOIN stimuli s ON s.id = q.stimulus_id "
                            + "WHERE eq.exam_id IN (" + inPlaceholders + ") "
                            + "ORDER BY eq.exam_id ASC, eq.order_index ASC, q.id ASC",
                    examIds.toArray()
            );
        }

        if ("csv".equals(format)) {
            StringBuilder csv = new StringBuilder();
            csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of(
                    "record_type", "exam_code", "title", "description", "duration_minutes",
                    "is_public", "skill", "section_sort_order", "order_index", "question_code", "part_code", "stimulus_code"
            )));
            for (Map<String, Object> ex : exams) {
                String eCode = ex.get("examCode") != null ? String.valueOf(ex.get("examCode")) : "EXAM_" + ex.get("id");
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of(
                        "EXAM", eCode, strOrEmpty(ex.get("title")), strOrEmpty(ex.get("description")),
                        strOrEmpty(ex.get("durationMinutes")), strOrEmpty(ex.get("isPublic")),
                        strOrEmpty(ex.get("skillGroup")), "", "", "", "", ""
                )));
            }
            for (ExamSection sec : allSections) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of(
                        "SECTION", codeByExamId.getOrDefault(sec.getExamId(), ""), strOrEmpty(sec.getTitle()),
                        strOrEmpty(sec.getDescription()), strOrEmpty(sec.getDurationMinutes()),
                        "", strOrEmpty(sec.getSkill()), strOrEmpty(sec.getSortOrder()),
                        strOrEmpty(sec.getQuestionCount()), "", "", ""
                )));
            }
            for (Map<String, Object> row : allExamQuestions) {
                Integer eid = ((Number) getCaseInsensitive(row, "exam_id")).intValue();
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of(
                        "QUESTION_LINK",
                        codeByExamId.getOrDefault(eid, ""),
                        "", "", "", "",
                        strOrEmpty(getCaseInsensitive(row, "resolved_skill")),
                        "",
                        strOrEmpty(getCaseInsensitive(row, "order_index")),
                        strOrEmpty(getCaseInsensitive(row, "question_code")),
                        strOrEmpty(getCaseInsensitive(row, "part")),
                        strOrEmpty(getCaseInsensitive(row, "stimulus_code"))
                )));
            }
            return new ExportPayload(
                    SpreadsheetSafetyUtil.utf8WithBom(csv.toString()),
                    "text/csv; charset=UTF-8",
                    SpreadsheetSafetyUtil.sanitizeFilename("gotoeic_exams_export", "csv")
            );
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = SpreadsheetSafetyUtil.createHeaderStyle(wb);

            Sheet exSheet = wb.createSheet("Exams");
            List<String> exHeaders = List.of("exam_code", "title", "description", "duration_minutes",
                    "is_public", "question_count", "section_count", "skills", "skill_group", "created_at");
            SpreadsheetSafetyUtil.writeRow(exSheet, 0, exHeaders, headerStyle);
            for (int i = 0; i < exams.size(); i++) {
                Map<String, Object> ex = exams.get(i);
                String eCode = ex.get("examCode") != null ? String.valueOf(ex.get("examCode")) : "EXAM_" + ex.get("id");
                SpreadsheetSafetyUtil.writeRow(exSheet, i + 1, List.of(
                        eCode,
                        strOrEmpty(ex.get("title")),
                        strOrEmpty(ex.get("description")),
                        strOrEmpty(ex.get("durationMinutes")),
                        strOrEmpty(ex.get("isPublic")),
                        strOrEmpty(ex.get("questionCount")),
                        strOrEmpty(ex.get("sectionCount")),
                        strOrEmpty(ex.get("skills")),
                        strOrEmpty(ex.get("skillGroup")),
                        strOrEmpty(ex.get("createdAt"))
                ), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(exSheet, exHeaders.size());

            Sheet secSheet = wb.createSheet("Exam_Sections");
            List<String> secHeaders = List.of("exam_code", "skill", "title", "duration_minutes", "question_count", "sort_order", "description");
            SpreadsheetSafetyUtil.writeRow(secSheet, 0, secHeaders, headerStyle);
            for (int i = 0; i < allSections.size(); i++) {
                ExamSection s = allSections.get(i);
                SpreadsheetSafetyUtil.writeRow(secSheet, i + 1, List.of(
                        codeByExamId.getOrDefault(s.getExamId(), ""),
                        strOrEmpty(s.getSkill()),
                        strOrEmpty(s.getTitle()),
                        strOrEmpty(s.getDurationMinutes()),
                        strOrEmpty(s.getQuestionCount()),
                        strOrEmpty(s.getSortOrder()),
                        strOrEmpty(s.getDescription())
                ), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(secSheet, secHeaders.size());

            Sheet eqSheet = wb.createSheet("Exam_Questions");
            List<String> eqHeaders = List.of("exam_code", "order_index", "question_id", "question_code", "skill", "part_code", "stimulus_code", "stimulus_order");
            SpreadsheetSafetyUtil.writeRow(eqSheet, 0, eqHeaders, headerStyle);
            for (int i = 0; i < allExamQuestions.size(); i++) {
                Map<String, Object> r = allExamQuestions.get(i);
                Integer eid = ((Number) getCaseInsensitive(r, "exam_id")).intValue();
                SpreadsheetSafetyUtil.writeRow(eqSheet, i + 1, List.of(
                        codeByExamId.getOrDefault(eid, ""),
                        strOrEmpty(getCaseInsensitive(r, "order_index")),
                        strOrEmpty(getCaseInsensitive(r, "question_id")),
                        strOrEmpty(getCaseInsensitive(r, "question_code")),
                        strOrEmpty(getCaseInsensitive(r, "resolved_skill")),
                        strOrEmpty(getCaseInsensitive(r, "part")),
                        strOrEmpty(getCaseInsensitive(r, "stimulus_code")),
                        strOrEmpty(getCaseInsensitive(r, "stimulus_order"))
                ), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(eqSheet, eqHeaders.size());

            wb.write(out);
            return new ExportPayload(
                    out.toByteArray(),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    SpreadsheetSafetyUtil.sanitizeFilename("gotoeic_exams_export", "xlsx")
            );
        }
    }

    @SuppressWarnings("unchecked")
    public ExportPayload exportAnalytics(String formatRaw, String preset, String startDate, String endDate, String skill)
            throws IOException {
        String format = normalizeFormat(formatRaw);
        AdminAnalyticsService.DateRangeFilter filter = analyticsService.resolveFilters(preset, startDate, endDate, skill);
        Map<String, Object> data = analyticsService.getFullAnalyticsSummary(filter);

        Map<String, Object> summary = (Map<String, Object>) data.get("summary");
        Map<String, Object> qStats = (Map<String, Object>) data.get("questions");
        Map<String, Object> exStats = (Map<String, Object>) data.get("exams");
        Map<String, Object> perf = (Map<String, Object>) data.get("performance");
        Map<String, Object> mcqPerf = (Map<String, Object>) perf.get("mcqScoreStats");
        Map<String, Object> lPerf = (Map<String, Object>) perf.get("listeningScaledStats");
        Map<String, Object> rPerf = (Map<String, Object>) perf.get("readingScaledStats");
        Map<String, Object> swPerf = (Map<String, Object>) perf.get("speakingWritingStats");

        List<List<Object>> summaryRows = List.of(
                List.of("Filter Preset", strOrEmpty(filter.preset())),
                List.of("Filter Start Date", strOrEmpty(filter.startDate())),
                List.of("Filter End Date", strOrEmpty(filter.endDate())),
                List.of("Filter Skill", strOrEmpty(filter.skill())),
                List.of("Total Users", summary.get("totalUsers")),
                List.of("Active Users", summary.get("activeUsers")),
                List.of("Inactive Users", summary.get("inactiveUsers")),
                List.of("Total Exams", summary.get("totalExams")),
                List.of("Public Exams", summary.get("publicExams")),
                List.of("Draft Exams", summary.get("draftExams")),
                List.of("Total Questions", summary.get("totalQuestions")),
                List.of("Total Stimuli", summary.get("totalStimuli")),
                List.of("Total Media Assets", summary.get("totalMediaAssets")),
                List.of("Completed Attempts (All Time)", summary.get("completedAttempts")),
                List.of("Completed Attempts (Filtered)", exStats.get("completedAttempts")),
                List.of("MCQ Completed Attempts (Filtered)", exStats.get("mcqCompletedAttempts")),
                List.of("MCQ Average Score (0-10)", mcqPerf.get("avgScore") != null ? mcqPerf.get("avgScore") : "Unavailable"),
                List.of("Listening Scaled Avg (5-495)", lPerf.get("avgScore") != null ? lPerf.get("avgScore") : "Unavailable"),
                List.of("Reading Scaled Avg (5-495)", rPerf.get("avgScore") != null ? rPerf.get("avgScore") : "Unavailable"),
                List.of("Speaking Attempts", swPerf.get("speakingAttempts")),
                List.of("Writing Attempts", swPerf.get("writingAttempts")),
                List.of("Pending Review Details (S&W)", swPerf.get("pendingReviewCount"))
        );

        List<Map<String, Object>> byExam = (List<Map<String, Object>>) exStats.getOrDefault("byExam", List.of());
        List<Map<String, Object>> trends = (List<Map<String, Object>>) exStats.getOrDefault("completionTrends", List.of());

        if ("csv".equals(format)) {
            StringBuilder csv = new StringBuilder();
            csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of("section", "category", "label", "value", "extra")));
            for (List<Object> sr : summaryRows) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of("SUMMARY_KPI", sr.get(0), "", sr.get(1), "")));
            }
            for (Map<String, Object> m : (List<Map<String, Object>>) qStats.getOrDefault("bySkill", List.of())) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of("QUESTIONS_BY_SKILL", m.get("label"), "", m.get("count"), "")));
            }
            for (Map<String, Object> m : (List<Map<String, Object>>) qStats.getOrDefault("byPart", List.of())) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of("QUESTIONS_BY_PART", m.get("label"), "", m.get("count"), "")));
            }
            for (Map<String, Object> ex : byExam) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of(
                        "EXAM_ACTIVITY", strOrEmpty(ex.get("examCode")), strOrEmpty(ex.get("title")),
                        ex.get("completedAttempts"),
                        ex.get("avgMcqScore") != null ? "MCQ Avg=" + ex.get("avgMcqScore") : "Unavailable"
                )));
            }
            for (Map<String, Object> b : (List<Map<String, Object>>) mcqPerf.getOrDefault("distribution", List.of())) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of("MCQ_SCORE_DIST", b.get("range"), "", b.get("count"), "")));
            }
            for (Map<String, Object> t : trends) {
                csv.append(SpreadsheetSafetyUtil.buildCsvLine(List.of("COMPLETION_TREND", t.get("date"), "", t.get("completedAttempts"), "total=" + t.get("totalAttempts"))));
            }
            return new ExportPayload(
                    SpreadsheetSafetyUtil.utf8WithBom(csv.toString()),
                    "text/csv; charset=UTF-8",
                    SpreadsheetSafetyUtil.sanitizeFilename("gotoeic_analytics_report", "csv")
            );
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = SpreadsheetSafetyUtil.createHeaderStyle(wb);

            Sheet s1 = wb.createSheet("Summary_KPIs");
            SpreadsheetSafetyUtil.writeRow(s1, 0, List.of("Metric", "Value"), headerStyle);
            for (int i = 0; i < summaryRows.size(); i++) {
                SpreadsheetSafetyUtil.writeRow(s1, i + 1, List.of(summaryRows.get(i).get(0), strOrEmpty(summaryRows.get(i).get(1))), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(s1, 2);

            Sheet s2 = wb.createSheet("Question_Distribution");
            SpreadsheetSafetyUtil.writeRow(s2, 0, List.of("Dimension", "Label", "Count"), headerStyle);
            int qIdx = 1;
            for (String[] dim : new String[][]{
                    {"Skill", "bySkill"}, {"Part", "byPart"}, {"Topic", "byTopic"}, {"Level", "byLevel"}, {"QuestionType", "byQuestionType"}
            }) {
                for (Map<String, Object> m : (List<Map<String, Object>>) qStats.getOrDefault(dim[1], List.of())) {
                    SpreadsheetSafetyUtil.writeRow(s2, qIdx++, List.of(dim[0], strOrEmpty(m.get("label")), m.get("count")), null);
                }
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(s2, 3);

            Sheet s3 = wb.createSheet("Exam_Activity");
            SpreadsheetSafetyUtil.writeRow(s3, 0, List.of("Exam Code", "Title", "Is Public", "Total Attempts", "Completed", "MCQ Samples", "MCQ Avg Score"), headerStyle);
            for (int i = 0; i < byExam.size(); i++) {
                Map<String, Object> ex = byExam.get(i);
                SpreadsheetSafetyUtil.writeRow(s3, i + 1, List.of(
                        strOrEmpty(ex.get("examCode")),
                        strOrEmpty(ex.get("title")),
                        strOrEmpty(ex.get("isPublic")),
                        ex.get("totalAttempts"),
                        ex.get("completedAttempts"),
                        ex.get("mcqSamples"),
                        ex.get("avgMcqScore") != null ? ex.get("avgMcqScore") : "Unavailable"
                ), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(s3, 7);

            Sheet s4 = wb.createSheet("Score_Distribution");
            SpreadsheetSafetyUtil.writeRow(s4, 0, List.of("Score Model", "Bucket Range", "Count"), headerStyle);
            int pIdx = 1;
            for (Map<String, Object> b : (List<Map<String, Object>>) mcqPerf.getOrDefault("distribution", List.of())) {
                SpreadsheetSafetyUtil.writeRow(s4, pIdx++, List.of("MCQ Internal (0-10)", b.get("range"), b.get("count")), null);
            }
            for (Map<String, Object> b : (List<Map<String, Object>>) lPerf.getOrDefault("distribution", List.of())) {
                SpreadsheetSafetyUtil.writeRow(s4, pIdx++, List.of("Listening Scaled (5-495)", b.get("range"), b.get("count")), null);
            }
            for (Map<String, Object> b : (List<Map<String, Object>>) rPerf.getOrDefault("distribution", List.of())) {
                SpreadsheetSafetyUtil.writeRow(s4, pIdx++, List.of("Reading Scaled (5-495)", b.get("range"), b.get("count")), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(s4, 3);

            Sheet s5 = wb.createSheet("Completion_Trends");
            SpreadsheetSafetyUtil.writeRow(s5, 0, List.of("Date", "Total Attempts", "Completed Attempts"), headerStyle);
            for (int i = 0; i < trends.size(); i++) {
                Map<String, Object> t = trends.get(i);
                SpreadsheetSafetyUtil.writeRow(s5, i + 1, List.of(strOrEmpty(t.get("date")), t.get("totalAttempts"), t.get("completedAttempts")), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(s5, 3);

            wb.write(out);
            return new ExportPayload(
                    out.toByteArray(),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    SpreadsheetSafetyUtil.sanitizeFilename("gotoeic_analytics_report", "xlsx")
            );
        }
    }

    private Map<Integer, Map<String, Object>> loadOwnTextColumnsForQuestions(List<Map<String, Object>> questions) {
        Map<Integer, Map<String, Object>> map = new HashMap<>();
        if (questions.isEmpty()) return map;
        List<Integer> ids = questions.stream().map(q -> ((Number) q.get("id")).intValue()).toList();
        String placeholders = String.join(",", ids.stream().map(x -> "?").toList());
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, explanation_detail, translation_vi, passage_text, transcript_en, transcript_vi, "
                        + "sample_answer, rubric, hide_options_during_test, hide_content_during_test "
                        + "FROM questions WHERE id IN (" + placeholders + ")",
                ids.toArray()
        );
        for (Map<String, Object> r : rows) {
            int qid = ((Number) getCaseInsensitive(r, "id")).intValue();
            Map<String, Object> entry = new HashMap<>();
            entry.put("explanationDetail", getCaseInsensitive(r, "explanation_detail"));
            entry.put("translationVi", getCaseInsensitive(r, "translation_vi"));
            entry.put("passageText", getCaseInsensitive(r, "passage_text"));
            entry.put("transcriptEn", getCaseInsensitive(r, "transcript_en"));
            entry.put("transcriptVi", getCaseInsensitive(r, "transcript_vi"));
            entry.put("sampleAnswer", getCaseInsensitive(r, "sample_answer"));
            entry.put("rubric", getCaseInsensitive(r, "rubric"));
            entry.put("hideOptions", getCaseInsensitive(r, "hide_options_during_test"));
            entry.put("hideContent", getCaseInsensitive(r, "hide_content_during_test"));
            map.put(qid, entry);
        }
        return map;
    }

    private Object getCaseInsensitive(Map<String, Object> row, String key) {
        if (row.containsKey(key)) return row.get(key);
        return row.get(key.toUpperCase(Locale.ROOT));
    }

    private String strOrEmpty(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
