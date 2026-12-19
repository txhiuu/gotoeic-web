package com.nhom5.toeicbackend.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Dịch vụ thống kê & phân tích dữ liệu quản trị WP-7.1 dựa hoàn toàn trên truy vấn SQL tổng hợp thật.
 * Không gộp đơn vị điểm khác nhau (MCQ 0–10 vs L/R 5–495 vs S&W tự đánh giá) và không nhân bản bản ghi khi JOIN.
 */
@Service
public class AdminAnalyticsService {

    public static final ZoneId ANALYTICS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> VALID_SKILLS = Set.of("ALL", "LISTENING", "READING", "SPEAKING", "WRITING");
    private static final Set<String> VALID_PRESETS = Set.of("7D", "30D", "90D", "YEAR", "ALL", "CUSTOM");

    private static final String QUESTION_SKILL_SQL =
            "COALESCE(UPPER(p.skill), CASE "
                    + "WHEN UPPER(q.question_type) = 'SPEAKING' THEN 'SPEAKING' "
                    + "WHEN UPPER(q.question_type) = 'WRITING' THEN 'WRITING' "
                    + "WHEN LOWER(COALESCE(q.part, '')) LIKE 'part 1%' "
                    + "  OR LOWER(COALESCE(q.part, '')) LIKE 'part 2%' "
                    + "  OR LOWER(COALESCE(q.part, '')) LIKE 'part 3%' "
                    + "  OR LOWER(COALESCE(q.part, '')) LIKE 'part 4%' THEN 'LISTENING' "
                    + "ELSE 'READING' END)";

    // Lọc đúng lượt nộp bài trắc nghiệm (loại trừ Speaking/Writing vốn lưu score = 0.0)
    private static final String IS_MCQ_ATTEMPT_SQL =
            "(UPPER(COALESCE(er.skill, '')) NOT IN ('SPEAKING', 'WRITING') "
                    + "AND (er.total_listening IS NOT NULL OR er.total_reading IS NOT NULL "
                    + "     OR EXISTS (SELECT 1 FROM user_exam_details ued WHERE ued.user_exam_id = er.id AND ued.is_correct IS NOT NULL)))";

    public static class AnalyticsBadRequestException extends RuntimeException {
        private final HttpStatus status;

        public AnalyticsBadRequestException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }

    public record DateRangeFilter(
            String preset,
            LocalDate startDate,
            LocalDate endDate,
            Instant startInclusive,
            Instant endExclusive,
            String skill
    ) {
        public Map<String, Object> toMetadataMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("preset", preset);
            m.put("startDate", startDate != null ? startDate.toString() : null);
            m.put("endDate", endDate != null ? endDate.toString() : null);
            m.put("timezone", ANALYTICS_ZONE.getId());
            m.put("skill", skill);
            return m;
        }
    }

    private final JdbcTemplate jdbcTemplate;

    public AdminAnalyticsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public DateRangeFilter resolveFilters(String presetRaw, String startDateRaw, String endDateRaw, String skillRaw) {
        String preset = (presetRaw == null || presetRaw.isBlank()) ? "ALL" : presetRaw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_PRESETS.contains(preset)) {
            throw new AnalyticsBadRequestException(HttpStatus.BAD_REQUEST,
                    "Khoảng thời gian (preset) không hợp lệ. Hỗ trợ: 7d, 30d, 90d, year, all, custom.");
        }

        String skill = (skillRaw == null || skillRaw.isBlank()) ? "ALL" : skillRaw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_SKILLS.contains(skill)) {
            throw new AnalyticsBadRequestException(HttpStatus.BAD_REQUEST,
                    "Kỹ năng lọc không hợp lệ (ALL, LISTENING, READING, SPEAKING, WRITING).");
        }

        LocalDate today = LocalDate.now(ANALYTICS_ZONE);
        LocalDate start = null;
        LocalDate end = null;

        if ("CUSTOM".equals(preset) || (startDateRaw != null && !startDateRaw.isBlank()) || (endDateRaw != null && !endDateRaw.isBlank())) {
            preset = "CUSTOM";
            if (startDateRaw == null || startDateRaw.isBlank() || endDateRaw == null || endDateRaw.isBlank()) {
                throw new AnalyticsBadRequestException(HttpStatus.BAD_REQUEST,
                        "Chế độ lọc tùy chọn yêu cầu cả startDate và endDate (YYYY-MM-DD).");
            }
            try {
                start = LocalDate.parse(startDateRaw.trim());
                end = LocalDate.parse(endDateRaw.trim());
            } catch (DateTimeParseException ex) {
                throw new AnalyticsBadRequestException(HttpStatus.BAD_REQUEST,
                        "Định dạng ngày không hợp lệ. Vui lòng dùng YYYY-MM-DD.");
            }
            if (start.isAfter(end)) {
                throw new AnalyticsBadRequestException(HttpStatus.BAD_REQUEST,
                        "Ngày bắt đầu không được lớn hơn ngày kết thúc.");
            }
        } else {
            switch (preset) {
                case "7D" -> {
                    end = today;
                    start = today.minusDays(6);
                }
                case "30D" -> {
                    end = today;
                    start = today.minusDays(29);
                }
                case "90D" -> {
                    end = today;
                    start = today.minusDays(89);
                }
                case "YEAR" -> {
                    end = today;
                    start = LocalDate.of(today.getYear(), 1, 1);
                }
                default -> {
                    // ALL: toàn bộ dữ liệu
                }
            }
        }

        Instant startInstant = start != null ? start.atStartOfDay(ANALYTICS_ZONE).toInstant() : null;
        Instant endInstant = end != null ? end.plusDays(1).atStartOfDay(ANALYTICS_ZONE).toInstant() : null;
        return new DateRangeFilter(preset, start, end, startInstant, endInstant, skill);
    }

    public Map<String, Object> getSystemSummary() {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT "
                        + "(SELECT COUNT(*) FROM users) AS total_users, "
                        + "(SELECT COUNT(*) FROM users WHERE is_active = TRUE) AS active_users, "
                        + "(SELECT COUNT(*) FROM users WHERE is_active = FALSE) AS inactive_users, "
                        + "(SELECT COUNT(*) FROM exams) AS total_exams, "
                        + "(SELECT COUNT(*) FROM exams WHERE is_public = TRUE) AS public_exams, "
                        + "(SELECT COUNT(*) FROM exams WHERE is_public = FALSE) AS draft_exams, "
                        + "(SELECT COUNT(*) FROM questions) AS total_questions, "
                        + "(SELECT COUNT(*) FROM stimuli) AS total_stimuli, "
                        + "(SELECT COUNT(*) FROM media_assets) AS total_media_assets, "
                        + "(SELECT COUNT(*) FROM exam_results WHERE UPPER(status) = 'SUBMITTED') AS completed_attempts"
        );
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalUsers", toLong(row, "total_users"));
        out.put("activeUsers", toLong(row, "active_users"));
        out.put("inactiveUsers", toLong(row, "inactive_users"));
        out.put("totalExams", toLong(row, "total_exams"));
        out.put("publicExams", toLong(row, "public_exams"));
        out.put("draftExams", toLong(row, "draft_exams"));
        out.put("totalQuestions", toLong(row, "total_questions"));
        out.put("totalStimuli", toLong(row, "total_stimuli"));
        out.put("totalMediaAssets", toLong(row, "total_media_assets"));
        out.put("completedAttempts", toLong(row, "completed_attempts"));
        return out;
    }

    public Map<String, Object> getQuestionAnalytics() {
        Map<String, Object> summaryRow = jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS total_q, "
                        + "SUM(CASE WHEN explanation IS NOT NULL AND TRIM(explanation) <> '' THEN 1 ELSE 0 END) AS with_explanation, "
                        + "SUM(CASE WHEN stimulus_id IS NOT NULL THEN 1 ELSE 0 END) AS with_stimulus, "
                        + "SUM(CASE WHEN (audio_url IS NOT NULL AND TRIM(audio_url) <> '') "
                        + "            OR (image_url IS NOT NULL AND TRIM(image_url) <> '') THEN 1 ELSE 0 END) AS with_own_media "
                        + "FROM questions"
        );

        List<Map<String, Object>> bySkill = queryRows(
                "SELECT " + QUESTION_SKILL_SQL + " AS label, COUNT(*) AS cnt "
                        + "FROM questions q LEFT JOIN parts p ON p.id = q.part_id "
                        + "GROUP BY label ORDER BY cnt DESC, label ASC"
        );

        List<Map<String, Object>> byPart = queryRows(
                "SELECT COALESCE(p.code, q.part, 'Chưa gắn Part') AS label, "
                        + "MIN(COALESCE(p.sort_order, 999)) AS sort_ord, COUNT(*) AS cnt "
                        + "FROM questions q LEFT JOIN parts p ON p.id = q.part_id "
                        + "GROUP BY label ORDER BY sort_ord ASC, label ASC"
        );

        List<Map<String, Object>> byTopic = queryRows(
                "SELECT COALESCE(t.name, 'Chưa gán Chủ đề') AS label, COUNT(*) AS cnt "
                        + "FROM questions q LEFT JOIN topics t ON t.id = q.topic_id "
                        + "GROUP BY label ORDER BY cnt DESC, label ASC"
        );

        List<Map<String, Object>> byLevel = queryRows(
                "SELECT COALESCE(lv.name, 'Chưa gán Mức độ') AS label, "
                        + "MIN(COALESCE(lv.sort_order, 999)) AS sort_ord, COUNT(*) AS cnt "
                        + "FROM questions q LEFT JOIN levels lv ON lv.id = q.level_id "
                        + "GROUP BY label ORDER BY sort_ord ASC, label ASC"
        );

        List<Map<String, Object>> byType = queryRows(
                "SELECT UPPER(COALESCE(q.question_type, 'MCQ')) AS label, COUNT(*) AS cnt "
                        + "FROM questions q GROUP BY label ORDER BY cnt DESC, label ASC"
        );

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("totalQuestions", toLong(summaryRow, "total_q"));
        body.put("withExplanation", toLong(summaryRow, "with_explanation"));
        body.put("withStimulus", toLong(summaryRow, "with_stimulus"));
        body.put("withOwnMedia", toLong(summaryRow, "with_own_media"));
        body.put("bySkill", bySkill);
        body.put("byPart", byPart);
        body.put("byTopic", byTopic);
        body.put("byLevel", byLevel);
        body.put("byQuestionType", byType);
        return body;
    }

    public Map<String, Object> getExamActivityAnalytics(DateRangeFilter filter) {
        List<Object> params = new ArrayList<>();
        String erWhere = buildExamResultWhere(filter, "er", params);

        Map<String, Object> totalsRow = jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS total_attempts, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' THEN 1 ELSE 0 END) AS completed_attempts, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' AND " + IS_MCQ_ATTEMPT_SQL + " THEN 1 ELSE 0 END) AS mcq_completed, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' AND UPPER(COALESCE(er.skill, '')) = 'SPEAKING' THEN 1 ELSE 0 END) AS speaking_attempts, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' AND UPPER(COALESCE(er.skill, '')) = 'WRITING' THEN 1 ELSE 0 END) AS writing_attempts "
                        + "FROM exam_results er " + erWhere,
                params.toArray()
        );

        List<Object> examParams = new ArrayList<>();
        String examWhere = buildExamResultWhere(filter, "er", examParams);
        List<Map<String, Object>> byExam = jdbcTemplate.query(
                "SELECT e.id, e.exam_code, e.title, e.is_public, "
                        + "COUNT(er.id) AS total_attempts, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' THEN 1 ELSE 0 END) AS completed_attempts, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' AND " + IS_MCQ_ATTEMPT_SQL + " THEN 1 ELSE 0 END) AS mcq_samples, "
                        + "AVG(CASE WHEN UPPER(er.status) = 'SUBMITTED' AND " + IS_MCQ_ATTEMPT_SQL + " THEN CAST(er.score AS DOUBLE PRECISION) ELSE NULL END) AS avg_mcq_score "
                        + "FROM exam_results er "
                        + "JOIN exams e ON e.id = er.exam_id "
                        + examWhere
                        + " GROUP BY e.id, e.exam_code, e.title, e.is_public "
                        + "ORDER BY total_attempts DESC, e.id ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("examId", rs.getInt("id"));
                    m.put("examCode", rs.getString("exam_code"));
                    m.put("title", rs.getString("title"));
                    m.put("isPublic", rs.getBoolean("is_public"));
                    m.put("totalAttempts", rs.getLong("total_attempts"));
                    m.put("completedAttempts", rs.getLong("completed_attempts"));
                    long mcqSamples = rs.getLong("mcq_samples");
                    m.put("mcqSamples", mcqSamples);
                    m.put("avgMcqScore", mcqSamples > 0 ? round2(rs.getDouble("avg_mcq_score")) : null);
                    return m;
                },
                examParams.toArray()
        );

        List<Object> skillParams = new ArrayList<>();
        String skillWhere = buildExamResultWhere(filter, "er", skillParams);
        List<Map<String, Object>> bySkill = jdbcTemplate.query(
                "SELECT UPPER(COALESCE(NULLIF(TRIM(er.skill), ''), 'FULL_OR_MIXED')) AS skill_label, "
                        + "COUNT(*) AS cnt "
                        + "FROM exam_results er " + skillWhere
                        + " GROUP BY skill_label ORDER BY cnt DESC, skill_label ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("label", rs.getString("skill_label"));
                    m.put("count", rs.getLong("cnt"));
                    return m;
                },
                skillParams.toArray()
        );

        List<Object> trendParams = new ArrayList<>();
        String trendWhere = buildExamResultWhere(filter, "er", trendParams);
        List<Map<String, Object>> completionTrends = jdbcTemplate.query(
                "SELECT CAST(er.submitted_at AS DATE) AS day_date, "
                        + "COUNT(*) AS total_attempts, "
                        + "SUM(CASE WHEN UPPER(er.status) = 'SUBMITTED' THEN 1 ELSE 0 END) AS completed_attempts "
                        + "FROM exam_results er " + trendWhere
                        + " GROUP BY CAST(er.submitted_at AS DATE) "
                        + "ORDER BY day_date ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("date", rs.getString("day_date"));
                    m.put("totalAttempts", rs.getLong("total_attempts"));
                    m.put("completedAttempts", rs.getLong("completed_attempts"));
                    return m;
                },
                trendParams.toArray()
        );

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("filters", filter.toMetadataMap());
        body.put("totalAttempts", toLong(totalsRow, "total_attempts"));
        body.put("completedAttempts", toLong(totalsRow, "completed_attempts"));
        body.put("mcqCompletedAttempts", toLong(totalsRow, "mcq_completed"));
        body.put("speakingAttempts", toLong(totalsRow, "speaking_attempts"));
        body.put("writingAttempts", toLong(totalsRow, "writing_attempts"));
        body.put("byExam", byExam);
        body.put("bySkill", bySkill);
        body.put("completionTrends", completionTrends);
        return body;
    }

    public Map<String, Object> getPerformanceAnalytics(DateRangeFilter filter) {
        List<Object> mcqParams = new ArrayList<>();
        String mcqWhere = buildExamResultWhere(filter, "er", mcqParams)
                + " AND UPPER(er.status) = 'SUBMITTED' AND " + IS_MCQ_ATTEMPT_SQL;

        Map<String, Object> mcqAgg = jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS samples, "
                        + "AVG(CAST(er.score AS DOUBLE PRECISION)) AS avg_val, "
                        + "MIN(CAST(er.score AS DOUBLE PRECISION)) AS min_val, "
                        + "MAX(CAST(er.score AS DOUBLE PRECISION)) AS max_val, "
                        + "SUM(CASE WHEN er.score <= 2.0 THEN 1 ELSE 0 END) AS b_0_2, "
                        + "SUM(CASE WHEN er.score > 2.0 AND er.score <= 4.0 THEN 1 ELSE 0 END) AS b_2_4, "
                        + "SUM(CASE WHEN er.score > 4.0 AND er.score <= 6.0 THEN 1 ELSE 0 END) AS b_4_6, "
                        + "SUM(CASE WHEN er.score > 6.0 AND er.score <= 8.0 THEN 1 ELSE 0 END) AS b_6_8, "
                        + "SUM(CASE WHEN er.score > 8.0 THEN 1 ELSE 0 END) AS b_8_10 "
                        + "FROM exam_results er " + mcqWhere,
                mcqParams.toArray()
        );

        long mcqSamples = toLong(mcqAgg, "samples");
        Map<String, Object> mcqStats = new LinkedHashMap<>();
        mcqStats.put("sampleSize", mcqSamples);
        mcqStats.put("avgScore", mcqSamples > 0 ? round2(toDouble(mcqAgg, "avg_val")) : null);
        mcqStats.put("minScore", mcqSamples > 0 ? round2(toDouble(mcqAgg, "min_val")) : null);
        mcqStats.put("maxScore", mcqSamples > 0 ? round2(toDouble(mcqAgg, "max_val")) : null);
        mcqStats.put("scaleNote", "Thang điểm trắc nghiệm nội bộ GoToeic (0.0 – 10.0), không gộp Speaking/Writing.");
        mcqStats.put("distribution", List.of(
                bucket("0.0 - 2.0", toLong(mcqAgg, "b_0_2")),
                bucket("2.1 - 4.0", toLong(mcqAgg, "b_2_4")),
                bucket("4.1 - 6.0", toLong(mcqAgg, "b_4_6")),
                bucket("6.1 - 8.0", toLong(mcqAgg, "b_6_8")),
                bucket("8.1 - 10.0", toLong(mcqAgg, "b_8_10"))
        ));

        Map<String, Object> listeningScaled = queryScaledToeicStats(filter, "listening_toeic_score",
                "Điểm quy đổi hệ thống phần Listening (5 – 495, mang tính tham khảo).");
        Map<String, Object> readingScaled = queryScaledToeicStats(filter, "reading_toeic_score",
                "Điểm quy đổi hệ thống phần Reading (5 – 495, mang tính tham khảo).");

        // Speaking & Writing activity (từ bảng chuyên biệt + grading_status)
        List<Object> swWhereParams = new ArrayList<>();
        String swWhere = buildExamResultWhere(filter, "er", swWhereParams) + " AND UPPER(er.status) = 'SUBMITTED'";
        Map<String, Object> swAttemptsRow = jdbcTemplate.queryForMap(
                "SELECT "
                        + "SUM(CASE WHEN UPPER(COALESCE(er.skill, '')) = 'SPEAKING' THEN 1 ELSE 0 END) AS spk_attempts, "
                        + "SUM(CASE WHEN UPPER(COALESCE(er.skill, '')) = 'WRITING' THEN 1 ELSE 0 END) AS wrt_attempts "
                        + "FROM exam_results er " + swWhere,
                swWhereParams.toArray()
        );

        List<Object> pendingParams = new ArrayList<>();
        String pendingWhere = buildExamResultWhere(filter, "er", pendingParams);
        Long pendingReviewCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_exam_details ued "
                        + "JOIN exam_results er ON er.id = ued.user_exam_id "
                        + pendingWhere + " AND UPPER(ued.grading_status) = 'PENDING_REVIEW'",
                Long.class,
                pendingParams.toArray()
        );

        List<Object> spkSubParams = new ArrayList<>();
        String spkSubWhere = buildCreatedAtWhere(filter, "ss.created_at", spkSubParams);
        Long spkRecordings = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM speaking_submissions ss " + spkSubWhere,
                Long.class,
                spkSubParams.toArray()
        );

        List<Object> wrtSubParams = new ArrayList<>();
        String wrtSubWhere = buildCreatedAtWhere(filter, "ws.submitted_at", wrtSubParams);
        Long wrtSubmitted = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM writing_submissions ws " + wrtSubWhere + " AND ws.is_draft = FALSE",
                Long.class,
                wrtSubParams.toArray()
        );

        Map<String, Object> swStats = new LinkedHashMap<>();
        swStats.put("speakingAttempts", toLong(swAttemptsRow, "spk_attempts"));
        swStats.put("writingAttempts", toLong(swAttemptsRow, "wrt_attempts"));
        swStats.put("speakingRecordings", spkRecordings != null ? spkRecordings : 0L);
        swStats.put("writingSubmitted", wrtSubmitted != null ? wrtSubmitted : 0L);
        swStats.put("pendingReviewCount", pendingReviewCount != null ? pendingReviewCount : 0L);
        swStats.put("note", "Speaking & Writing dùng tự đánh giá/chờ chấm (is_correct IS NULL), tách biệt khỏi điểm MCQ.");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("filters", filter.toMetadataMap());
        body.put("mcqScoreStats", mcqStats);
        body.put("listeningScaledStats", listeningScaled);
        body.put("readingScaledStats", readingScaled);
        body.put("speakingWritingStats", swStats);
        return body;
    }

    public Map<String, Object> getFullAnalyticsSummary(DateRangeFilter filter) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("filters", filter.toMetadataMap());
        body.put("summary", getSystemSummary());
        body.put("questions", getQuestionAnalytics());
        body.put("exams", getExamActivityAnalytics(filter));
        body.put("performance", getPerformanceAnalytics(filter));
        return body;
    }

    private Map<String, Object> queryScaledToeicStats(DateRangeFilter filter, String columnName, String note) {
        List<Object> params = new ArrayList<>();
        String where = buildExamResultWhere(filter, "er", params)
                + " AND UPPER(er.status) = 'SUBMITTED' AND er." + columnName + " IS NOT NULL";
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS samples, "
                        + "AVG(CAST(er." + columnName + " AS DOUBLE PRECISION)) AS avg_val, "
                        + "MIN(er." + columnName + ") AS min_val, "
                        + "MAX(er." + columnName + ") AS max_val, "
                        + "SUM(CASE WHEN er." + columnName + " <= 150 THEN 1 ELSE 0 END) AS b_1, "
                        + "SUM(CASE WHEN er." + columnName + " > 150 AND er." + columnName + " <= 250 THEN 1 ELSE 0 END) AS b_2, "
                        + "SUM(CASE WHEN er." + columnName + " > 250 AND er." + columnName + " <= 350 THEN 1 ELSE 0 END) AS b_3, "
                        + "SUM(CASE WHEN er." + columnName + " > 350 AND er." + columnName + " <= 450 THEN 1 ELSE 0 END) AS b_4, "
                        + "SUM(CASE WHEN er." + columnName + " > 450 THEN 1 ELSE 0 END) AS b_5 "
                        + "FROM exam_results er " + where,
                params.toArray()
        );
        long samples = toLong(row, "samples");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sampleSize", samples);
        out.put("avgScore", samples > 0 ? round2(toDouble(row, "avg_val")) : null);
        out.put("minScore", samples > 0 ? toLong(row, "min_val") : null);
        out.put("maxScore", samples > 0 ? toLong(row, "max_val") : null);
        out.put("scaleNote", note);
        out.put("distribution", List.of(
                bucket("5 - 150", toLong(row, "b_1")),
                bucket("155 - 250", toLong(row, "b_2")),
                bucket("255 - 350", toLong(row, "b_3")),
                bucket("355 - 450", toLong(row, "b_4")),
                bucket("455 - 495", toLong(row, "b_5"))
        ));
        return out;
    }

    private String buildExamResultWhere(DateRangeFilter filter, String alias, List<Object> params) {
        StringBuilder sb = new StringBuilder("WHERE 1=1");
        if (filter.startInclusive() != null) {
            sb.append(" AND ").append(alias).append(".submitted_at >= ?");
            params.add(Timestamp.from(filter.startInclusive()));
        }
        if (filter.endExclusive() != null) {
            sb.append(" AND ").append(alias).append(".submitted_at < ?");
            params.add(Timestamp.from(filter.endExclusive()));
        }
        if (filter.skill() != null && !"ALL".equalsIgnoreCase(filter.skill())) {
            String sk = filter.skill().toUpperCase(Locale.ROOT);
            if ("LISTENING".equals(sk)) {
                sb.append(" AND (UPPER(COALESCE(").append(alias).append(".skill, '')) = 'LISTENING' "
                        + "OR ").append(alias).append(".total_listening IS NOT NULL)");
            } else if ("READING".equals(sk)) {
                sb.append(" AND (UPPER(COALESCE(").append(alias).append(".skill, '')) = 'READING' "
                        + "OR ").append(alias).append(".total_reading IS NOT NULL)");
            } else {
                sb.append(" AND UPPER(COALESCE(").append(alias).append(".skill, '')) = ?");
                params.add(sk);
            }
        }
        return sb.toString();
    }

    private String buildCreatedAtWhere(DateRangeFilter filter, String colExpr, List<Object> params) {
        StringBuilder sb = new StringBuilder("WHERE 1=1");
        if (filter.startInclusive() != null) {
            sb.append(" AND ").append(colExpr).append(" >= ?");
            params.add(Timestamp.from(filter.startInclusive()));
        }
        if (filter.endExclusive() != null) {
            sb.append(" AND ").append(colExpr).append(" < ?");
            params.add(Timestamp.from(filter.endExclusive()));
        }
        return sb.toString();
    }

    private List<Map<String, Object>> queryRows(String sql) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", rs.getString("label"));
            m.put("count", rs.getLong("cnt"));
            return m;
        });
    }

    private Map<String, Object> bucket(String rangeLabel, long count) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("range", rangeLabel);
        b.put("count", count);
        return b;
    }

    private long toLong(Map<String, Object> row, String key) {
        Object val = row.get(key);
        if (val == null) {
            val = row.get(key.toUpperCase(Locale.ROOT));
        }
        return val instanceof Number n ? n.longValue() : 0L;
    }

    private double toDouble(Map<String, Object> row, String key) {
        Object val = row.get(key);
        if (val == null) {
            val = row.get(key.toUpperCase(Locale.ROOT));
        }
        return val instanceof Number n ? n.doubleValue() : 0.0;
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
