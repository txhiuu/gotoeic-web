package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dto.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Service tính toán thống kê cá nhân học viên (GET /api/stats/me)
 * và bảng xếp hạng công bằng (GET /api/leaderboard) trực tiếp từ Database.
 *
 * Nguyên tắc bắt buộc (WP-E2):
 * - Chỉ tính lượt làm bài đã nộp (status = 'SUBMITTED').
 * - Tính tỷ lệ MCQ trực tiếp từ user_exam_details có is_correct IS NOT NULL, loại bỏ Speaking/Writing.
 * - Tuyệt đối không suy diễn điểm Speaking/Writing từ is_correct hay từ MCQ.
 * - Mọi tính toán thời gian thống nhất theo múi giờ Asia/Ho_Chi_Minh.
 * - Bảng xếp hạng chỉ lấy tài khoản STUDENT đang hoạt động, bài MOCK FULL_TEST có đủ L&R TOEIC score.
 */
@Service
@Transactional(readOnly = true)
public class StudentStatsService {

    public static final ZoneId STATS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final int DEFAULT_LEADERBOARD_LIMIT = 10;
    public static final int MAX_LEADERBOARD_LIMIT = 50;
    public static final int MIN_PART_QUESTIONS_FOR_WEAKEST = 2;

    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private static final String RANKING_POLICY_CODE = "MOCK_FULL_TEST_LR_TOEIC";
    private static final String RANKING_POLICY_DESCRIPTION =
            "Xếp hạng theo tổng điểm TOEIC Listening & Reading (thang 990) cao nhất từ các bài thi thử "
                    + "(MOCK - FULL_TEST) đã nộp của học viên đang hoạt động. Không gộp bài Practice hoặc Speaking/Writing tự đánh giá.";
    private static final List<String> TIE_BREAKER_RULES = List.of(
            "1. Tổng điểm TOEIC Listening & Reading (0-990) cao hơn",
            "2. Tỷ lệ chính xác L&R (%) trên bài thi đạt điểm cao hơn",
            "3. Số câu L&R trả lời đúng nhiều hơn",
            "4. Thời điểm hoàn thành đạt thành tích sớm hơn"
    );

    private static final String ELIGIBLE_LEADERBOARD_WHERE =
            "WHERE UPPER(COALESCE(u.role, '')) = 'STUDENT' "
                    + "  AND u.is_active = TRUE "
                    + "  AND UPPER(COALESCE(er.status, '')) = 'SUBMITTED' "
                    + "  AND UPPER(COALESCE(er.exam_type, '')) = 'MOCK' "
                    + "  AND UPPER(COALESCE(er.section_mode, 'FULL_TEST')) = 'FULL_TEST' "
                    + "  AND UPPER(COALESCE(er.skill, '')) NOT IN ('SPEAKING', 'WRITING') "
                    + "  AND er.listening_toeic_score IS NOT NULL "
                    + "  AND er.reading_toeic_score IS NOT NULL "
                    + "  AND COALESCE(er.total_listening, 0) > 0 "
                    + "  AND COALESCE(er.total_reading, 0) > 0";

    private static final Map<String, String> CANONICAL_PART_NAMES = Map.of(
            "Part 1", "Photographs",
            "Part 2", "Question-Response",
            "Part 3", "Conversations",
            "Part 4", "Short Talks",
            "Part 5", "Incomplete Sentences",
            "Part 6", "Text Completion",
            "Part 7", "Reading Comprehension"
    );

    private final JdbcTemplate jdbcTemplate;

    public StudentStatsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String normalizePeriod(String rawPeriod) {
        if (rawPeriod == null || rawPeriod.isBlank()) {
            return "all";
        }
        String normalized = rawPeriod.trim().toLowerCase(Locale.ROOT);
        if ("7d".equals(normalized) || "30d".equals(normalized) || "all".equals(normalized)) {
            return normalized;
        }
        throw new IllegalArgumentException("Tham số period không hợp lệ (chỉ hỗ trợ 7d, 30d hoặc all).");
    }

    public int validateLeaderboardLimit(Integer rawLimit) {
        if (rawLimit == null) {
            return DEFAULT_LEADERBOARD_LIMIT;
        }
        if (rawLimit < 1 || rawLimit > MAX_LEADERBOARD_LIMIT) {
            throw new IllegalArgumentException(
                    "Tham số limit phải nằm trong khoảng từ 1 đến " + MAX_LEADERBOARD_LIMIT + ".");
        }
        return rawLimit;
    }

    public StudentStatsDto getStudentStats(int userId, String rawPeriod) {
        String period = normalizePeriod(rawPeriod);
        Timestamp cutoff = resolveCutoffTimestamp(period);

        List<AttemptRow> attempts = fetchSubmittedAttempts(userId, cutoff);
        List<DetailBucketRow> detailBuckets = fetchSubmittedDetailBuckets(userId, cutoff);
        Map<String, PartMeta> partMetaByCode = loadMcqPartMeta();

        // Index detail buckets by exam_results.id
        Map<Integer, AttemptDetailSummary> detailByAttemptId = new HashMap<>();
        Map<String, PartAccumulator> partAccumulators = new LinkedHashMap<>();

        int totalMcqQuestions = 0;
        int totalMcqCorrect = 0;
        int listeningMcqTotal = 0;
        int listeningMcqCorrect = 0;
        int readingMcqTotal = 0;
        int readingMcqCorrect = 0;

        int speakingTasksTotal = 0;
        int speakingTasksCompleted = 0;
        int writingTasksTotal = 0;
        int writingTasksCompleted = 0;

        for (DetailBucketRow b : detailBuckets) {
            AttemptDetailSummary att = detailByAttemptId.computeIfAbsent(b.resultId(), k -> new AttemptDetailSummary());
            att.mcqTotal += b.mcqTotal();
            att.mcqCorrect += b.mcqCorrect();
            att.speakingTotal += b.speakingTotal();
            att.speakingCompleted += b.speakingCompleted();
            att.writingTotal += b.writingTotal();
            att.writingCompleted += b.writingCompleted();

            speakingTasksTotal += b.speakingTotal();
            speakingTasksCompleted += b.speakingCompleted();
            writingTasksTotal += b.writingTotal();
            writingTasksCompleted += b.writingCompleted();

            if (b.mcqTotal() > 0) {
                totalMcqQuestions += b.mcqTotal();
                totalMcqCorrect += b.mcqCorrect();

                CanonicalPart resolved = resolveCanonicalPart(b.partId(), b.partCode(), b.partName(),
                        b.partSkill(), b.partSortOrder(), b.questionPart(), partMetaByCode);
                if ("LISTENING".equals(resolved.skill())) {
                    att.listeningMcqTotal += b.mcqTotal();
                    listeningMcqTotal += b.mcqTotal();
                    listeningMcqCorrect += b.mcqCorrect();
                } else {
                    att.readingMcqTotal += b.mcqTotal();
                    readingMcqTotal += b.mcqTotal();
                    readingMcqCorrect += b.mcqCorrect();
                }

                PartAccumulator acc = partAccumulators.computeIfAbsent(
                        resolved.partCode(),
                        k -> new PartAccumulator(resolved.partId(), resolved.partCode(),
                                resolved.partName(), resolved.skill(), resolved.sortOrder()));
                acc.answered += b.mcqTotal();
                acc.correct += b.mcqCorrect();
            }
        }

        int totalSubmittedAttempts = attempts.size();
        int mcqAttemptsCount = 0;
        double mcqScore10Sum = 0.0;

        Integer bestToeicLrScore = null;
        Integer latestToeicLrScore = null;

        int fullTestAttemptsCount = 0;
        int practiceAttemptsCount = 0;

        int listeningAttemptsCount = 0;
        int listeningToeicCount = 0;
        double listeningToeicSum = 0.0;
        Integer bestListeningToeic = null;

        int readingAttemptsCount = 0;
        int readingToeicCount = 0;
        double readingToeicSum = 0.0;
        Integer bestReadingToeic = null;

        int speakingAttemptsCount = 0;
        int writingAttemptsCount = 0;
        Timestamp lastAttemptAt = attempts.isEmpty() ? null : attempts.get(0).submittedAt();

        Map<LocalDate, DayAccumulator> trendByDay = new TreeMap<>();
        List<StudentRecentAttemptDto> recentAttempts = new ArrayList<>();

        for (AttemptRow a : attempts) {
            AttemptDetailSummary det = detailByAttemptId.getOrDefault(a.id(), new AttemptDetailSummary());
            boolean hasMcqInAttempt = det.mcqTotal > 0;
            if (hasMcqInAttempt) {
                mcqAttemptsCount++;
                mcqScore10Sum += a.score();
            }

            boolean isPractice = "PRACTICE".equalsIgnoreCase(a.examType())
                    || "PRACTICE".equalsIgnoreCase(a.sectionMode());
            if (isPractice) {
                practiceAttemptsCount++;
            } else {
                fullTestAttemptsCount++;
            }

            boolean hasListening = det.listeningMcqTotal > 0
                    || (a.totalListening() != null && a.totalListening() > 0)
                    || "LISTENING".equalsIgnoreCase(a.skill());
            if (hasListening) {
                listeningAttemptsCount++;
            }
            if (a.listeningToeicScore() != null && a.totalListening() != null && a.totalListening() > 0) {
                listeningToeicCount++;
                listeningToeicSum += a.listeningToeicScore();
                bestListeningToeic = bestListeningToeic == null
                        ? a.listeningToeicScore()
                        : Math.max(bestListeningToeic, a.listeningToeicScore());
            }

            boolean hasReading = det.readingMcqTotal > 0
                    || (a.totalReading() != null && a.totalReading() > 0)
                    || "READING".equalsIgnoreCase(a.skill());
            if (hasReading) {
                readingAttemptsCount++;
            }
            if (a.readingToeicScore() != null && a.totalReading() != null && a.totalReading() > 0) {
                readingToeicCount++;
                readingToeicSum += a.readingToeicScore();
                bestReadingToeic = bestReadingToeic == null
                        ? a.readingToeicScore()
                        : Math.max(bestReadingToeic, a.readingToeicScore());
            }

            boolean hasSpeaking = det.speakingTotal > 0 || "SPEAKING".equalsIgnoreCase(a.skill());
            if (hasSpeaking) {
                speakingAttemptsCount++;
            }
            boolean hasWriting = det.writingTotal > 0 || "WRITING".equalsIgnoreCase(a.skill());
            if (hasWriting) {
                writingAttemptsCount++;
            }

            boolean isComparableLrMock = "MOCK".equalsIgnoreCase(a.examType())
                    && (a.sectionMode() == null || "FULL_TEST".equalsIgnoreCase(a.sectionMode()))
                    && !"SPEAKING".equalsIgnoreCase(a.skill())
                    && !"WRITING".equalsIgnoreCase(a.skill())
                    && a.listeningToeicScore() != null && a.readingToeicScore() != null
                    && a.totalListening() != null && a.totalListening() > 0
                    && a.totalReading() != null && a.totalReading() > 0;

            Integer lrToeicTotal = isComparableLrMock
                    ? a.listeningToeicScore() + a.readingToeicScore()
                    : null;
            if (lrToeicTotal != null) {
                if (latestToeicLrScore == null) {
                    latestToeicLrScore = lrToeicTotal; // attempts ordered DESC
                }
                bestToeicLrScore = bestToeicLrScore == null
                        ? lrToeicTotal
                        : Math.max(bestToeicLrScore, lrToeicTotal);
            }

            if (a.submittedAt() != null) {
                LocalDate day = a.submittedAt().toInstant().atZone(STATS_ZONE).toLocalDate();
                DayAccumulator dAcc = trendByDay.computeIfAbsent(day, k -> new DayAccumulator());
                dAcc.attemptsCount++;
                dAcc.mcqQuestions += det.mcqTotal;
                dAcc.mcqCorrect += det.mcqCorrect;
                if (hasMcqInAttempt) {
                    dAcc.mcqAttemptCount++;
                    dAcc.score10Sum += a.score();
                }
                if (lrToeicTotal != null) {
                    dAcc.lrMockCount++;
                    dAcc.lrToeicSum += lrToeicTotal;
                }
            }

            if (recentAttempts.size() < 5) {
                recentAttempts.add(new StudentRecentAttemptDto(
                        a.id(),
                        a.examId(),
                        a.examTitle() != null && !a.examTitle().isBlank() ? a.examTitle() : ("Đề thi #" + a.examId()),
                        a.examType(),
                        a.sectionMode(),
                        a.skill(),
                        a.score(),
                        a.totalCorrect(),
                        a.totalQuestions(),
                        a.listeningToeicScore(),
                        a.readingToeicScore(),
                        a.durationSeconds(),
                        a.submittedAt()
                ));
            }
        }

        Double mcqAccuracyPercent = totalMcqQuestions > 0
                ? round1((double) totalMcqCorrect / totalMcqQuestions * 100.0)
                : null;
        Double averageMcqScore10 = mcqAttemptsCount > 0
                ? round1(mcqScore10Sum / mcqAttemptsCount)
                : null;

        StudentOverviewStatsDto overview = new StudentOverviewStatsDto(
                totalSubmittedAttempts,
                mcqAttemptsCount,
                totalMcqQuestions,
                totalMcqCorrect,
                mcqAccuracyPercent,
                averageMcqScore10,
                bestToeicLrScore,
                latestToeicLrScore,
                fullTestAttemptsCount,
                practiceAttemptsCount,
                listeningAttemptsCount,
                readingAttemptsCount,
                speakingAttemptsCount,
                writingAttemptsCount,
                lastAttemptAt
        );

        SkillStatsDto listening = new SkillStatsDto(
                "LISTENING",
                listeningAttemptsCount,
                listeningMcqTotal,
                listeningMcqCorrect,
                listeningMcqTotal > 0 ? round1((double) listeningMcqCorrect / listeningMcqTotal * 100.0) : null,
                listeningToeicCount > 0 ? round1(listeningToeicSum / listeningToeicCount) : null,
                bestListeningToeic
        );

        SkillStatsDto reading = new SkillStatsDto(
                "READING",
                readingAttemptsCount,
                readingMcqTotal,
                readingMcqCorrect,
                readingMcqTotal > 0 ? round1((double) readingMcqCorrect / readingMcqTotal * 100.0) : null,
                readingToeicCount > 0 ? round1(readingToeicSum / readingToeicCount) : null,
                bestReadingToeic
        );

        SpeakingWritingStatsDto speakingWriting = new SpeakingWritingStatsDto(
                speakingAttemptsCount,
                writingAttemptsCount,
                speakingTasksTotal,
                speakingTasksCompleted,
                writingTasksTotal,
                writingTasksCompleted,
                "SELF_EVALUATION",
                "Speaking và Writing được lưu để tự đánh giá theo bài mẫu & rubric, không tính vào điểm MCQ hoặc tỷ lệ đúng trắc nghiệm."
        );

        List<PartStatsDto> parts = partAccumulators.values().stream()
                .sorted(Comparator.comparingInt((PartAccumulator p) -> p.sortOrder)
                        .thenComparing(p -> p.partCode))
                .map(p -> new PartStatsDto(
                        p.partId,
                        p.partCode,
                        p.partName,
                        p.skill,
                        p.answered,
                        p.correct,
                        p.answered > 0 ? round1((double) p.correct / p.answered * 100.0) : null
                ))
                .toList();

        PartStatsDto weakestPart = parts.stream()
                .filter(p -> p.answeredQuestions() >= MIN_PART_QUESTIONS_FOR_WEAKEST && p.accuracyPercent() != null)
                .min(Comparator.comparingDouble(PartStatsDto::accuracyPercent)
                        .thenComparing(Comparator.comparingInt(PartStatsDto::answeredQuestions).reversed())
                        .thenComparing(PartStatsDto::partCode))
                .orElse(null);

        String weakestPartNote;
        if (parts.isEmpty()) {
            weakestPartNote = "Chưa có dữ liệu câu hỏi trắc nghiệm theo Part trong giai đoạn đã chọn.";
        } else if (weakestPart == null) {
            weakestPartNote = "Chưa đủ dữ liệu để xác định Part yếu nhất (cần tối thiểu "
                    + MIN_PART_QUESTIONS_FOR_WEAKEST + " câu trắc nghiệm đã chấm trong cùng một Part).";
        } else if (weakestPart.accuracyPercent() >= 100.0) {
            weakestPart = null;
            weakestPartNote = "Bạn đang đạt độ chính xác 100% ở các Part có đủ dữ liệu.";
        } else {
            weakestPartNote = "Part có tỷ lệ chính xác thấp nhất trong số các Part có từ "
                    + MIN_PART_QUESTIONS_FOR_WEAKEST + " câu trắc nghiệm đã chấm trở lên.";
        }

        List<TrendPointDto> trends = trendByDay.entrySet().stream()
                .map(e -> {
                    DayAccumulator d = e.getValue();
                    return new TrendPointDto(
                            e.getKey().format(ISO_DATE),
                            d.attemptsCount,
                            d.mcqQuestions,
                            d.mcqCorrect,
                            d.mcqQuestions > 0 ? round1((double) d.mcqCorrect / d.mcqQuestions * 100.0) : null,
                            d.mcqAttemptCount > 0 ? round1(d.score10Sum / d.mcqAttemptCount) : null,
                            d.lrMockCount > 0 ? (int) Math.round(d.lrToeicSum / d.lrMockCount) : null
                    );
                })
                .toList();

        return new StudentStatsDto(
                period,
                STATS_ZONE.getId(),
                overview,
                listening,
                reading,
                speakingWriting,
                parts,
                weakestPart,
                weakestPartNote,
                trends,
                recentAttempts
        );
    }

    public LeaderboardResponseDto getLeaderboard(Integer rawLimit, Integer activeViewerUserId) {
        int limit = validateLeaderboardLimit(rawLimit);

        String countSql = "SELECT COUNT(DISTINCT u.id) "
                + "FROM exam_results er "
                + "JOIN users u ON u.id = er.user_id "
                + ELIGIBLE_LEADERBOARD_WHERE;
        Integer totalRanked = jdbcTemplate.queryForObject(countSql, Integer.class);
        int totalRankedStudents = totalRanked != null ? totalRanked : 0;

        if (totalRankedStudents == 0) {
            return new LeaderboardResponseDto(
                    limit,
                    0,
                    RANKING_POLICY_CODE,
                    RANKING_POLICY_DESCRIPTION,
                    TIE_BREAKER_RULES,
                    List.of()
            );
        }

        String sql = "SELECT ranked.user_id, ranked.full_name, ranked.toeic_score, "
                + "       ranked.listening_toeic_score, ranked.reading_toeic_score, "
                + "       ranked.lr_correct, ranked.lr_total, ranked.accuracy_ratio, "
                + "       ranked.exam_title, ranked.submitted_at "
                + "FROM ( "
                + "    SELECT u.id AS user_id, "
                + "           u.full_name, "
                + "           (er.listening_toeic_score + er.reading_toeic_score) AS toeic_score, "
                + "           er.listening_toeic_score, "
                + "           er.reading_toeic_score, "
                + "           (COALESCE(er.correct_listening, 0) + COALESCE(er.correct_reading, 0)) AS lr_correct, "
                + "           (er.total_listening + er.total_reading) AS lr_total, "
                + "           CAST((COALESCE(er.correct_listening, 0) + COALESCE(er.correct_reading, 0)) AS DOUBLE PRECISION) "
                + "               / (er.total_listening + er.total_reading) AS accuracy_ratio, "
                + "           e.title AS exam_title, "
                + "           er.submitted_at, "
                + "           er.id AS result_id, "
                + "           ROW_NUMBER() OVER ( "
                + "               PARTITION BY u.id "
                + "               ORDER BY (er.listening_toeic_score + er.reading_toeic_score) DESC, "
                + "                        CAST((COALESCE(er.correct_listening, 0) + COALESCE(er.correct_reading, 0)) AS DOUBLE PRECISION) "
                + "                            / (er.total_listening + er.total_reading) DESC, "
                + "                        (COALESCE(er.correct_listening, 0) + COALESCE(er.correct_reading, 0)) DESC, "
                + "                        er.submitted_at ASC, "
                + "                        er.id ASC "
                + "           ) AS rn "
                + "    FROM exam_results er "
                + "    JOIN users u ON u.id = er.user_id "
                + "    LEFT JOIN exams e ON e.id = er.exam_id "
                + "    " + ELIGIBLE_LEADERBOARD_WHERE + " "
                + ") ranked "
                + "WHERE ranked.rn = 1 "
                + "ORDER BY ranked.toeic_score DESC, "
                + "         ranked.accuracy_ratio DESC, "
                + "         ranked.lr_correct DESC, "
                + "         ranked.submitted_at ASC, "
                + "         ranked.result_id ASC "
                + "LIMIT ?";

        List<LeaderboardEntryDto> entries = new ArrayList<>();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, limit);
        int rank = 1;
        for (Map<String, Object> row : rows) {
            Integer rowUserId = toIntObj(row.get("user_id"));
            String rawName = row.get("full_name") != null ? String.valueOf(row.get("full_name")).trim() : "";
            String displayName = rawName.isEmpty() ? "Học viên" : rawName;
            int toeicScore = toInt(row.get("toeic_score"));
            int listeningToeic = toInt(row.get("listening_toeic_score"));
            int readingToeic = toInt(row.get("reading_toeic_score"));
            int lrCorrect = toInt(row.get("lr_correct"));
            int lrTotal = toInt(row.get("lr_total"));
            double accuracyRatio = row.get("accuracy_ratio") instanceof Number n ? n.doubleValue() : 0.0;
            String examTitle = row.get("exam_title") != null && !String.valueOf(row.get("exam_title")).isBlank()
                    ? String.valueOf(row.get("exam_title"))
                    : "Đề thi thử TOEIC";
            Timestamp achievedAt = row.get("submitted_at") instanceof Timestamp ts ? ts : null;
            boolean isCurrentUser = activeViewerUserId != null && activeViewerUserId.equals(rowUserId);

            entries.add(new LeaderboardEntryDto(
                    rank++,
                    displayName,
                    toeicScore,
                    listeningToeic,
                    readingToeic,
                    lrCorrect,
                    lrTotal,
                    round1(accuracyRatio * 100.0),
                    examTitle,
                    achievedAt,
                    isCurrentUser
            ));
        }

        return new LeaderboardResponseDto(
                limit,
                totalRankedStudents,
                RANKING_POLICY_CODE,
                RANKING_POLICY_DESCRIPTION,
                TIE_BREAKER_RULES,
                entries
        );
    }

    private Timestamp resolveCutoffTimestamp(String period) {
        LocalDate today = LocalDate.now(STATS_ZONE);
        return switch (period) {
            case "7d" -> Timestamp.from(today.minusDays(6).atStartOfDay(STATS_ZONE).toInstant());
            case "30d" -> Timestamp.from(today.minusDays(29).atStartOfDay(STATS_ZONE).toInstant());
            default -> null;
        };
    }

    private List<AttemptRow> fetchSubmittedAttempts(int userId, Timestamp cutoff) {
        StringBuilder sql = new StringBuilder(
                "SELECT er.id, er.exam_id, e.title AS exam_title, "
                        + "er.score, er.total_correct, er.total_questions, er.submitted_at, "
                        + "er.exam_type, er.section_mode, er.skill, er.duration_seconds, "
                        + "er.correct_listening, er.total_listening, er.correct_reading, er.total_reading, "
                        + "er.listening_toeic_score, er.reading_toeic_score "
                        + "FROM exam_results er "
                        + "LEFT JOIN exams e ON e.id = er.exam_id "
                        + "WHERE er.user_id = ? "
                        + "  AND UPPER(COALESCE(er.status, '')) = 'SUBMITTED' ");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (cutoff != null) {
            sql.append("  AND er.submitted_at IS NOT NULL AND er.submitted_at >= ? ");
            params.add(cutoff);
        }
        sql.append("ORDER BY er.submitted_at DESC, er.id DESC");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new AttemptRow(
                rs.getInt("id"),
                rs.getInt("exam_id"),
                rs.getString("exam_title"),
                rs.getDouble("score"),
                rs.getInt("total_correct"),
                rs.getInt("total_questions"),
                rs.getTimestamp("submitted_at"),
                rs.getString("exam_type"),
                rs.getString("section_mode"),
                rs.getString("skill"),
                (Integer) rs.getObject("duration_seconds"),
                (Integer) rs.getObject("correct_listening"),
                (Integer) rs.getObject("total_listening"),
                (Integer) rs.getObject("correct_reading"),
                (Integer) rs.getObject("total_reading"),
                (Integer) rs.getObject("listening_toeic_score"),
                (Integer) rs.getObject("reading_toeic_score")
        ), params.toArray());
    }

    private List<DetailBucketRow> fetchSubmittedDetailBuckets(int userId, Timestamp cutoff) {
        StringBuilder sql = new StringBuilder(
                "SELECT er.id AS result_id, "
                        + "p.id AS part_id, p.code AS part_code, p.name AS part_name, p.skill AS part_skill, p.sort_order AS part_sort_order, "
                        + "q.part AS question_part, "
                        + "COUNT(CASE WHEN ued.is_correct IS NOT NULL "
                        + "            AND UPPER(COALESCE(ued.question_type, q.question_type, 'MCQ')) NOT IN ('SPEAKING', 'WRITING') "
                        + "           THEN 1 END) AS mcq_total, "
                        + "SUM(CASE WHEN ued.is_correct = 1 "
                        + "          AND UPPER(COALESCE(ued.question_type, q.question_type, 'MCQ')) NOT IN ('SPEAKING', 'WRITING') "
                        + "         THEN 1 ELSE 0 END) AS mcq_correct, "
                        + "COUNT(CASE WHEN UPPER(COALESCE(ued.question_type, q.question_type, '')) = 'SPEAKING' "
                        + "           THEN 1 END) AS speaking_total, "
                        + "COUNT(CASE WHEN UPPER(COALESCE(ued.question_type, q.question_type, '')) = 'SPEAKING' "
                        + "            AND (UPPER(COALESCE(ued.grading_status, '')) IN ('PENDING_REVIEW', 'SELF_EVALUATION', 'REVIEWED', 'SUBMITTED') "
                        + "                 OR (ued.audio_response_url IS NOT NULL AND TRIM(ued.audio_response_url) <> '')) "
                        + "           THEN 1 END) AS speaking_completed, "
                        + "COUNT(CASE WHEN UPPER(COALESCE(ued.question_type, q.question_type, '')) = 'WRITING' "
                        + "           THEN 1 END) AS writing_total, "
                        + "COUNT(CASE WHEN UPPER(COALESCE(ued.question_type, q.question_type, '')) = 'WRITING' "
                        + "            AND (UPPER(COALESCE(ued.grading_status, '')) IN ('PENDING_REVIEW', 'SELF_EVALUATION', 'REVIEWED', 'SUBMITTED') "
                        + "                 OR (ued.response_text IS NOT NULL AND TRIM(ued.response_text) <> '')) "
                        + "           THEN 1 END) AS writing_completed "
                        + "FROM user_exam_details ued "
                        + "JOIN exam_results er ON er.id = ued.user_exam_id "
                        + "LEFT JOIN questions q ON q.id = ued.questions_id "
                        + "LEFT JOIN parts p ON p.id = q.part_id "
                        + "WHERE er.user_id = ? "
                        + "  AND UPPER(COALESCE(er.status, '')) = 'SUBMITTED' ");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (cutoff != null) {
            sql.append("  AND er.submitted_at IS NOT NULL AND er.submitted_at >= ? ");
            params.add(cutoff);
        }
        sql.append("GROUP BY er.id, p.id, p.code, p.name, p.skill, p.sort_order, q.part");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new DetailBucketRow(
                rs.getInt("result_id"),
                (Integer) rs.getObject("part_id"),
                rs.getString("part_code"),
                rs.getString("part_name"),
                rs.getString("part_skill"),
                (Integer) rs.getObject("part_sort_order"),
                rs.getString("question_part"),
                rs.getInt("mcq_total"),
                rs.getInt("mcq_correct"),
                rs.getInt("speaking_total"),
                rs.getInt("speaking_completed"),
                rs.getInt("writing_total"),
                rs.getInt("writing_completed")
        ), params.toArray());
    }

    private Map<String, PartMeta> loadMcqPartMeta() {
        Map<String, PartMeta> map = new HashMap<>();
        List<PartMeta> rows = jdbcTemplate.query(
                "SELECT id, code, name, skill, sort_order FROM parts ORDER BY sort_order ASC, id ASC",
                (rs, rowNum) -> new PartMeta(
                        rs.getInt("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("skill"),
                        rs.getInt("sort_order")
                ));
        for (PartMeta m : rows) {
            if (m.code() != null) {
                map.putIfAbsent(m.code().trim().toLowerCase(Locale.ROOT), m);
            }
        }
        return map;
    }

    private CanonicalPart resolveCanonicalPart(
            Integer partId,
            String partCode,
            String partName,
            String partSkill,
            Integer partSortOrder,
            String questionPart,
            Map<String, PartMeta> metaByCode) {
        String raw = (partCode != null && !partCode.isBlank()) ? partCode : questionPart;
        if (raw != null && !raw.isBlank()) {
            String lower = raw.trim().toLowerCase(Locale.ROOT);
            if (lower.matches("^part\\s*([1-7])(?:\\s*[:\\-].*)?$")) {
                int digit = lower.replaceFirst("^part\\s*([1-7]).*$", "$1").charAt(0) - '0';
                String canonicalCode = "Part " + digit;
                PartMeta meta = metaByCode.get(canonicalCode.toLowerCase(Locale.ROOT));
                Integer resolvedId = partId != null ? partId : (meta != null ? meta.id() : null);
                String resolvedName = (partName != null && !partName.isBlank())
                        ? partName
                        : (meta != null && meta.name() != null ? meta.name() : CANONICAL_PART_NAMES.get(canonicalCode));
                String resolvedSkill = digit <= 4 ? "LISTENING" : "READING";
                int resolvedOrder = partSortOrder != null ? partSortOrder : (meta != null ? meta.sortOrder() : digit);
                return new CanonicalPart(resolvedId, canonicalCode, resolvedName, resolvedSkill, resolvedOrder);
            }
        }

        String fallbackCode = (raw != null && !raw.isBlank()) ? raw.trim() : "Khác";
        String fallbackSkill = (partSkill != null && !partSkill.isBlank())
                ? partSkill.trim().toUpperCase(Locale.ROOT)
                : "READING";
        int fallbackOrder = partSortOrder != null ? partSortOrder : 99;
        return new CanonicalPart(partId, fallbackCode, partName != null ? partName : fallbackCode, fallbackSkill, fallbackOrder);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static Integer toIntObj(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }

    private static int toInt(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private record AttemptRow(
            int id,
            int examId,
            String examTitle,
            double score,
            int totalCorrect,
            int totalQuestions,
            Timestamp submittedAt,
            String examType,
            String sectionMode,
            String skill,
            Integer durationSeconds,
            Integer correctListening,
            Integer totalListening,
            Integer correctReading,
            Integer totalReading,
            Integer listeningToeicScore,
            Integer readingToeicScore
    ) {}

    private record DetailBucketRow(
            int resultId,
            Integer partId,
            String partCode,
            String partName,
            String partSkill,
            Integer partSortOrder,
            String questionPart,
            int mcqTotal,
            int mcqCorrect,
            int speakingTotal,
            int speakingCompleted,
            int writingTotal,
            int writingCompleted
    ) {}

    private record PartMeta(int id, String code, String name, String skill, int sortOrder) {}

    private record CanonicalPart(Integer partId, String partCode, String partName, String skill, int sortOrder) {}

    private static class AttemptDetailSummary {
        int mcqTotal;
        int mcqCorrect;
        int listeningMcqTotal;
        int readingMcqTotal;
        int speakingTotal;
        int speakingCompleted;
        int writingTotal;
        int writingCompleted;
    }

    private static class PartAccumulator {
        final Integer partId;
        final String partCode;
        final String partName;
        final String skill;
        final int sortOrder;
        int answered;
        int correct;

        PartAccumulator(Integer partId, String partCode, String partName, String skill, int sortOrder) {
            this.partId = partId;
            this.partCode = partCode;
            this.partName = partName;
            this.skill = skill;
            this.sortOrder = sortOrder;
        }
    }

    private static class DayAccumulator {
        int attemptsCount;
        int mcqQuestions;
        int mcqCorrect;
        int mcqAttemptCount;
        double score10Sum;
        int lrMockCount;
        double lrToeicSum;
    }
}
