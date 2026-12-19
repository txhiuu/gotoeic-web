package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Question;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Repository
public class QuestionDAOImpl implements QuestionDAO {

    private final JdbcTemplate jdbcTemplate;

    public QuestionDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final String QUESTION_WITH_STIMULUS_SELECT =
            "SELECT q.id, q.content, q.option_a, q.option_b, q.option_c, q.option_d, q.correct_answer, "
                    + "q.explanation, q.part, q.part_id, q.question_type, "
                    + "COALESCE(q.passage_text, s.content_text) AS passage_text, "
                    + "q.sample_answer, q.time_note, q.keywords, "
                    + "COALESCE(q.audio_url, s.audio_url) AS audio_url, "
                    + "COALESCE(q.image_url, s.image_url) AS image_url, "
                    + "q.topic_id, q.level_id, q.question_code, q.stimulus_id, q.stimulus_order, "
                    + "q.task_number, q.prep_seconds, q.response_seconds, q.play_limit, "
                    + "q.hide_options_during_test, q.hide_content_during_test, "
                    + "COALESCE(q.transcript_en, s.transcript_en) AS transcript_en, "
                    + "COALESCE(q.transcript_vi, s.transcript_vi) AS transcript_vi, "
                    + "q.translation_vi, q.explanation_detail, q.rubric, q.created_at, "
                    + "s.stimulus_code AS stimulus_code, s.title AS stimulus_title, "
                    + "s.stimulus_type AS stimulus_type, s.documents_json AS documents_json, "
                    + "s.translation_vi AS stimulus_translation_vi ";

    @Override
    public List<Question> getAllQuestions() {
        String sql = QUESTION_WITH_STIMULUS_SELECT
                + ", (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                + "FROM questions q "
                + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                + "ORDER BY q.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Question.class));
    }

    @Override
    public List<Question> findByFilters(String part, Integer topicId, Integer levelId) {
        StringBuilder sql = new StringBuilder(
                QUESTION_WITH_STIMULUS_SELECT
                        + ", (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                        + "FROM questions q "
                        + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                        + "WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (part != null && !part.trim().isEmpty()) {
            sql.append(" AND LOWER(q.part) = ?");
            params.add(part.trim().toLowerCase(Locale.ROOT));
        }
        if (topicId != null) {
            sql.append(" AND q.topic_id = ?");
            params.add(topicId);
        }
        if (levelId != null) {
            sql.append(" AND q.level_id = ?");
            params.add(levelId);
        }
        sql.append(" ORDER BY q.id ASC");
        return jdbcTemplate.query(sql.toString(), new BeanPropertyRowMapper<>(Question.class), params.toArray());
    }

    private static final String PUBLIC_BANK_VISIBILITY_PREDICATE =
            "(NOT EXISTS (SELECT 1 FROM exams_questions eq2 WHERE eq2.question_id = q.id) "
                    + "OR EXISTS (SELECT 1 FROM exams_questions eq3 JOIN exams e3 ON e3.id = eq3.exam_id "
                    + "           WHERE eq3.question_id = q.id AND e3.is_public = TRUE))";

    private static final String PUBLIC_EXAM_ID_SUBQUERY =
            "(SELECT MIN(eq.exam_id) FROM exams_questions eq JOIN exams ep ON ep.id = eq.exam_id "
                    + "WHERE eq.question_id = q.id AND ep.is_public = TRUE) AS exam_id ";

    @Override
    public List<Question> findPublicBankByFilters(Integer topicId, Integer levelId) {
        return findPublicBankByFilters(null, topicId, levelId);
    }

    @Override
    public List<Question> findPublicBankByFilters(String part, Integer topicId, Integer levelId) {
        StringBuilder sql = new StringBuilder(
                QUESTION_WITH_STIMULUS_SELECT
                        + ", " + PUBLIC_EXAM_ID_SUBQUERY
                        + "FROM questions q "
                        + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                        + "WHERE " + PUBLIC_BANK_VISIBILITY_PREDICATE
        );
        List<Object> params = new ArrayList<>();
        if (part != null && !part.trim().isEmpty()) {
            sql.append(" AND LOWER(q.part) = ?");
            params.add(part.trim().toLowerCase(Locale.ROOT));
        }
        if (topicId != null) {
            sql.append(" AND q.topic_id = ?");
            params.add(topicId);
        }
        if (levelId != null) {
            sql.append(" AND q.level_id = ?");
            params.add(levelId);
        }
        sql.append(" ORDER BY q.id ASC");
        return jdbcTemplate.query(sql.toString(), new BeanPropertyRowMapper<>(Question.class), params.toArray());
    }

    @Override
    public List<Question> findQuestionsForExamFiltered(int examId, String skill, List<String> parts, Integer topicId, Integer levelId) {
        StringBuilder sql = new StringBuilder(
                QUESTION_WITH_STIMULUS_SELECT
                        + ", eq.exam_id AS exam_id "
                        + "FROM questions q "
                        + "JOIN exams_questions eq ON q.id = eq.question_id "
                        + "LEFT JOIN parts p ON p.id = q.part_id "
                        + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                        + "WHERE eq.exam_id = ?"
        );
        List<Object> params = new ArrayList<>();
        params.add(examId);

        if (skill != null && !skill.trim().isEmpty() && !"ALL".equalsIgnoreCase(skill.trim()) && !"MIXED".equalsIgnoreCase(skill.trim())) {
            sql.append(" AND UPPER(p.skill) = ?");
            params.add(skill.trim().toUpperCase(Locale.ROOT));
        }
        if (parts != null && !parts.isEmpty()) {
            List<String> normParts = parts.stream()
                    .filter(pt -> pt != null && !pt.isBlank())
                    .map(pt -> pt.trim().toLowerCase(Locale.ROOT))
                    .toList();
            if (!normParts.isEmpty()) {
                sql.append(" AND LOWER(q.part) IN (");
                for (int i = 0; i < normParts.size(); i++) {
                    if (i > 0) sql.append(", ");
                    sql.append("?");
                    params.add(normParts.get(i));
                }
                sql.append(")");
            }
        }
        if (topicId != null) {
            sql.append(" AND q.topic_id = ?");
            params.add(topicId);
        }
        if (levelId != null) {
            sql.append(" AND q.level_id = ?");
            params.add(levelId);
        }
        sql.append(" ORDER BY eq.order_index ASC, q.id ASC");
        return jdbcTemplate.query(sql.toString(), new BeanPropertyRowMapper<>(Question.class), params.toArray());
    }

    @Override
    public Question getQuestionById(int id) {
        String sql = QUESTION_WITH_STIMULUS_SELECT
                + ", (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                + "FROM questions q "
                + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                + "WHERE q.id = ?";
        try {
            return jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Question.class), id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    @Override
    public Optional<Question> findPublicQuestionById(int id) {
        String sql = QUESTION_WITH_STIMULUS_SELECT
                + ", " + PUBLIC_EXAM_ID_SUBQUERY
                + "FROM questions q "
                + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                + "WHERE q.id = ? AND " + PUBLIC_BANK_VISIBILITY_PREDICATE;
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Question.class), id));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Question> findRawById(int id) {
        String sql = "SELECT q.*, (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                + "FROM questions q WHERE q.id = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Question.class), id));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Question> findByQuestionCode(String questionCode) {
        if (questionCode == null || questionCode.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT q.*, (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                + "FROM questions q WHERE LOWER(q.question_code) = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(Question.class),
                    questionCode.trim().toLowerCase(Locale.ROOT)
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Map<String, Object>> findAdminQuestionsPaged(
            String search, String skill, String part, Integer topicId, Integer levelId, String questionType, int limit, int offset) {
        List<Object> params = new ArrayList<>();
        String where = buildAdminFilterWhere(search, skill, part, topicId, levelId, questionType, params);
        String sql = "SELECT q.id, q.question_code, q.content, q.option_a, q.option_b, q.option_c, q.option_d, "
                + "q.correct_answer, q.explanation, q.part, q.part_id, q.question_type, "
                + "COALESCE(UPPER(p.skill), CASE "
                + "  WHEN UPPER(q.question_type) = 'SPEAKING' THEN 'SPEAKING' "
                + "  WHEN UPPER(q.question_type) = 'WRITING' THEN 'WRITING' "
                + "  WHEN LOWER(COALESCE(q.part, '')) LIKE 'part 1%' OR LOWER(COALESCE(q.part, '')) LIKE 'part 2%' "
                + "       OR LOWER(COALESCE(q.part, '')) LIKE 'part 3%' OR LOWER(COALESCE(q.part, '')) LIKE 'part 4%' THEN 'LISTENING' "
                + "  ELSE 'READING' END) AS resolved_skill, "
                + "q.topic_id, t.name AS topic_name, q.level_id, lv.name AS level_name, "
                + "q.stimulus_id, q.stimulus_order, s.stimulus_code, s.title AS stimulus_title, s.stimulus_type, "
                + "q.audio_url AS own_audio_url, q.image_url AS own_image_url, "
                + "COALESCE(q.audio_url, s.audio_url) AS effective_audio_url, "
                + "COALESCE(q.image_url, s.image_url) AS effective_image_url, "
                + "q.task_number, q.prep_seconds, q.response_seconds, q.play_limit, q.keywords, q.time_note, "
                + "q.created_at, "
                + "(SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id, "
                + "(SELECT COUNT(*) FROM exams_questions eq WHERE eq.question_id = q.id) AS linked_exam_count, "
                + "(SELECT COUNT(*) FROM user_exam_details ued WHERE ued.questions_id = q.id) AS detail_count "
                + "FROM questions q "
                + "LEFT JOIN parts p ON p.id = q.part_id "
                + "LEFT JOIN topics t ON t.id = q.topic_id "
                + "LEFT JOIN levels lv ON lv.id = q.level_id "
                + "LEFT JOIN stimuli s ON s.id = q.stimulus_id "
                + where
                + " ORDER BY q.id DESC LIMIT ? OFFSET ?";
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getInt("id"));
            m.put("questionCode", rs.getString("question_code"));
            m.put("content", rs.getString("content"));
            m.put("optionA", rs.getString("option_a"));
            m.put("optionB", rs.getString("option_b"));
            m.put("optionC", rs.getString("option_c"));
            m.put("optionD", rs.getString("option_d"));
            m.put("correctAnswer", rs.getString("correct_answer"));
            m.put("explanation", rs.getString("explanation"));
            m.put("part", rs.getString("part"));
            m.put("partId", rs.getObject("part_id"));
            m.put("questionType", rs.getString("question_type"));
            m.put("skill", rs.getString("resolved_skill"));
            m.put("topicId", rs.getObject("topic_id"));
            m.put("topicName", rs.getString("topic_name"));
            m.put("levelId", rs.getObject("level_id"));
            m.put("levelName", rs.getString("level_name"));
            m.put("stimulusId", rs.getObject("stimulus_id"));
            m.put("stimulusOrder", rs.getObject("stimulus_order"));
            m.put("stimulusCode", rs.getString("stimulus_code"));
            m.put("stimulusTitle", rs.getString("stimulus_title"));
            m.put("stimulusType", rs.getString("stimulus_type"));
            m.put("ownAudioUrl", rs.getString("own_audio_url"));
            m.put("ownImageUrl", rs.getString("own_image_url"));
            m.put("audioUrl", rs.getString("effective_audio_url"));
            m.put("imageUrl", rs.getString("effective_image_url"));
            m.put("taskNumber", rs.getObject("task_number"));
            m.put("prepSeconds", rs.getObject("prep_seconds"));
            m.put("responseSeconds", rs.getObject("response_seconds"));
            m.put("playLimit", rs.getObject("play_limit"));
            m.put("keywords", rs.getString("keywords"));
            m.put("timeNote", rs.getString("time_note"));
            m.put("createdAt", rs.getTimestamp("created_at"));
            m.put("examId", rs.getObject("exam_id"));
            long linkedExams = rs.getLong("linked_exam_count");
            long detailCount = rs.getLong("detail_count");
            m.put("linkedExamCount", linkedExams);
            m.put("canDelete", linkedExams == 0 && detailCount == 0);
            return m;
        }, params.toArray());
    }

    @Override
    public long countAdminQuestions(
            String search, String skill, String part, Integer topicId, Integer levelId, String questionType) {
        List<Object> params = new ArrayList<>();
        String where = buildAdminFilterWhere(search, skill, part, topicId, levelId, questionType, params);
        String sql = "SELECT COUNT(*) FROM questions q "
                + "LEFT JOIN parts p ON p.id = q.part_id "
                + "LEFT JOIN stimuli s ON s.id = q.stimulus_id "
                + where;
        Long count = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
        return count != null ? count : 0L;
    }

    private String buildAdminFilterWhere(
            String search, String skill, String part, Integer topicId, Integer levelId, String questionType, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (search != null && !search.trim().isEmpty()) {
            String escaped = search.trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            String pattern = "%" + escaped + "%";
            where.append(" AND (LOWER(q.content) LIKE ? ESCAPE '!' "
                    + "OR LOWER(COALESCE(q.question_code, '')) LIKE ? ESCAPE '!' "
                    + "OR LOWER(COALESCE(s.stimulus_code, '')) LIKE ? ESCAPE '!' "
                    + "OR LOWER(COALESCE(s.title, '')) LIKE ? ESCAPE '!')");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill.trim())) {
            where.append(" AND COALESCE(UPPER(p.skill), CASE "
                    + "  WHEN UPPER(q.question_type) = 'SPEAKING' THEN 'SPEAKING' "
                    + "  WHEN UPPER(q.question_type) = 'WRITING' THEN 'WRITING' "
                    + "  WHEN LOWER(COALESCE(q.part, '')) LIKE 'part 1%' OR LOWER(COALESCE(q.part, '')) LIKE 'part 2%' "
                    + "       OR LOWER(COALESCE(q.part, '')) LIKE 'part 3%' OR LOWER(COALESCE(q.part, '')) LIKE 'part 4%' THEN 'LISTENING' "
                    + "  ELSE 'READING' END) = ?");
            params.add(skill.trim().toUpperCase(Locale.ROOT));
        }
        if (part != null && !part.isBlank() && !"ALL".equalsIgnoreCase(part.trim()) && !"all".equalsIgnoreCase(part.trim())) {
            where.append(" AND (LOWER(COALESCE(q.part, '')) = ? OR LOWER(COALESCE(p.code, '')) = ?)");
            String normPart = part.trim().toLowerCase(Locale.ROOT);
            params.add(normPart);
            params.add(normPart);
        }
        if (topicId != null) {
            where.append(" AND q.topic_id = ?");
            params.add(topicId);
        }
        if (levelId != null) {
            where.append(" AND q.level_id = ?");
            params.add(levelId);
        }
        if (questionType != null && !questionType.isBlank() && !"ALL".equalsIgnoreCase(questionType.trim())) {
            where.append(" AND UPPER(q.question_type) = ?");
            params.add(questionType.trim().toUpperCase(Locale.ROOT));
        }
        return where.toString();
    }

    @Override
    public boolean isLinkedToAnyExam(int questionId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exams_questions WHERE question_id = ?",
                Integer.class, questionId
        );
        return count != null && count > 0;
    }

    @Override
    public List<Map<String, Object>> findLinkedExams(int questionId) {
        String sql = "SELECT e.id, e.title, eq.order_index "
                + "FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id "
                + "WHERE eq.question_id = ? ORDER BY eq.order_index ASC, e.id ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getInt("id"));
            m.put("title", rs.getString("title"));
            m.put("orderIndex", rs.getInt("order_index"));
            return m;
        }, questionId);
    }

    @Override
    @Transactional
    public boolean unlinkFromUnusedExam(int questionId, int examId) {
        Integer examResultsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE exam_id = ?", Integer.class, examId);
        Integer questionDetailsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_exam_details WHERE questions_id = ?", Integer.class, questionId);
        if ((examResultsCount != null && examResultsCount > 0)
                || (questionDetailsCount != null && questionDetailsCount > 0)) {
            return false;
        }
        int deleted = jdbcTemplate.update(
                "DELETE FROM exams_questions WHERE exam_id = ? AND question_id = ?", examId, questionId);
        return deleted > 0;
    }

    @Override
    @Transactional
    public boolean addQuestion(Question q, int examId) {
        addQuestionFull(q, examId > 0 ? examId : null);
        return true;
    }

    @Override
    @Transactional
    public Question addQuestionFull(Question q, Integer examId) {
        Integer resolvedPartId = resolvePartId(q.getPartId(), q.getPart());
        String resolvedType = resolveQuestionType(q.getQuestionType(), q.getPart());

        String sql = "INSERT INTO questions ("
                + "content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, "
                + "part_id, question_type, passage_text, sample_answer, time_note, keywords, "
                + "audio_url, image_url, topic_id, level_id, question_code, stimulus_id, stimulus_order, "
                + "task_number, prep_seconds, response_seconds, play_limit, "
                + "hide_options_during_test, hide_content_during_test, "
                + "transcript_en, transcript_vi, translation_vi, explanation_detail, rubric"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        int rows = jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, q.getContent());
            ps.setString(2, q.getOptionA());
            ps.setString(3, q.getOptionB());
            ps.setString(4, q.getOptionC());
            ps.setString(5, q.getOptionD());
            ps.setString(6, q.getCorrectAnswer());
            ps.setString(7, q.getExplanation());
            ps.setString(8, q.getPart());
            ps.setObject(9, resolvedPartId);
            ps.setString(10, resolvedType);
            ps.setString(11, q.getPassageText());
            ps.setString(12, q.getSampleAnswer());
            ps.setString(13, q.getTimeNote());
            ps.setString(14, q.getKeywords());
            ps.setString(15, q.getAudioUrl());
            ps.setString(16, q.getImageUrl());
            ps.setObject(17, q.getTopicId());
            ps.setObject(18, q.getLevelId());
            ps.setString(19, q.getQuestionCode());
            ps.setObject(20, q.getStimulusId());
            ps.setObject(21, q.getStimulusOrder());
            ps.setObject(22, q.getTaskNumber());
            ps.setObject(23, q.getPrepSeconds());
            ps.setObject(24, q.getResponseSeconds());
            ps.setObject(25, q.getPlayLimit());
            ps.setBoolean(26, Boolean.TRUE.equals(q.getHideOptionsDuringTest()));
            ps.setBoolean(27, Boolean.TRUE.equals(q.getHideContentDuringTest()));
            ps.setString(28, q.getTranscriptEn());
            ps.setString(29, q.getTranscriptVi());
            ps.setString(30, q.getTranslationVi());
            ps.setString(31, q.getExplanationDetail());
            ps.setString(32, q.getRubric());
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKeys() == null ? null : keyHolder.getKeys().entrySet().stream()
                .filter(entry -> "id".equalsIgnoreCase(entry.getKey()))
                .map(entry -> entry.getValue() instanceof Number number ? number : null)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (rows == 0 || key == null) {
            throw new IllegalStateException("Không lấy được ID câu hỏi vừa tạo");
        }
        q.setId(key.intValue());
        if (examId != null && examId > 0) {
            int orderIndex = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(order_index), 0) + 1 FROM exams_questions WHERE exam_id = ?",
                    Integer.class,
                    examId);
            jdbcTemplate.update(
                    "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)",
                    examId, q.getId(), orderIndex);
        }
        return q;
    }

    @Override
    @Transactional
    public boolean updateQuestion(Question q) {
        return updateQuestionFull(q, q.getExamId() != null);
    }

    @Override
    @Transactional
    public boolean updateQuestionFull(Question q, boolean updateExamLink) {
        Integer resolvedPartId = resolvePartId(q.getPartId(), q.getPart());
        String resolvedType = resolveQuestionType(q.getQuestionType(), q.getPart());

        String sql = "UPDATE questions SET content = ?, option_a = ?, option_b = ?, option_c = ?, option_d = ?, "
                + "correct_answer = ?, explanation = ?, part = ?, part_id = ?, question_type = ?, "
                + "passage_text = ?, sample_answer = ?, time_note = ?, keywords = ?, "
                + "audio_url = ?, image_url = ?, topic_id = ?, level_id = ?, "
                + "question_code = ?, stimulus_id = ?, stimulus_order = ?, task_number = ?, "
                + "prep_seconds = ?, response_seconds = ?, play_limit = ?, "
                + "hide_options_during_test = ?, hide_content_during_test = ?, "
                + "transcript_en = ?, transcript_vi = ?, translation_vi = ?, "
                + "explanation_detail = ?, rubric = ? "
                + "WHERE id = ?";
        int rows = jdbcTemplate.update(sql,
                q.getContent(), q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD(),
                q.getCorrectAnswer(), q.getExplanation(), q.getPart(), resolvedPartId, resolvedType,
                q.getPassageText(), q.getSampleAnswer(), q.getTimeNote(), q.getKeywords(),
                q.getAudioUrl(), q.getImageUrl(), q.getTopicId(), q.getLevelId(),
                q.getQuestionCode(), q.getStimulusId(), q.getStimulusOrder(), q.getTaskNumber(),
                q.getPrepSeconds(), q.getResponseSeconds(), q.getPlayLimit(),
                Boolean.TRUE.equals(q.getHideOptionsDuringTest()),
                Boolean.TRUE.equals(q.getHideContentDuringTest()),
                q.getTranscriptEn(), q.getTranscriptVi(), q.getTranslationVi(),
                q.getExplanationDetail(), q.getRubric(), q.getId());

        if (rows > 0 && updateExamLink && q.getExamId() != null) {
            Integer alreadyLinked = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ? AND question_id = ?",
                    Integer.class, q.getExamId(), q.getId()
            );
            if (alreadyLinked == null || alreadyLinked == 0) {
                // Giữ an toàn: chỉ thay đổi liên kết đơn khi câu hỏi chưa có chi tiết bài thi
                Integer detailCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM user_exam_details WHERE questions_id = ?",
                        Integer.class, q.getId()
                );
                if (detailCount == null || detailCount == 0) {
                    jdbcTemplate.update("DELETE FROM exams_questions WHERE question_id = ?", q.getId());
                    int orderIndex = jdbcTemplate.queryForObject(
                            "SELECT COALESCE(MAX(order_index), 0) + 1 FROM exams_questions WHERE exam_id = ?",
                            Integer.class,
                            q.getExamId());
                    jdbcTemplate.update(
                            "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)",
                            q.getExamId(), q.getId(), orderIndex);
                }
            }
        }
        return rows > 0;
    }

    @Override
    public boolean deleteQuestion(int id) {
        String sql = "DELETE FROM questions WHERE id = ?";
        int rows = jdbcTemplate.update(sql, id);
        return rows > 0;
    }

    @Override
    public boolean hasExamResults(int questionId) {
        Integer detailCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_exam_details WHERE questions_id = ?",
                Integer.class,
                questionId
        );
        if (detailCount != null && detailCount > 0) {
            return true;
        }
        Integer examAttemptCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exams_questions eq "
                        + "JOIN exam_results er ON eq.exam_id = er.exam_id "
                        + "WHERE eq.question_id = ?",
                Integer.class,
                questionId
        );
        return examAttemptCount != null && examAttemptCount > 0;
    }

    @Override
    public List<Question> getCAUHOI(int examId) {
        String sql = QUESTION_WITH_STIMULUS_SELECT
                + ", eq.exam_id AS exam_id FROM questions q "
                + "JOIN exams_questions eq ON q.id = eq.question_id "
                + "LEFT JOIN stimuli s ON q.stimulus_id = s.id "
                + "WHERE eq.exam_id = ? ORDER BY eq.order_index ASC, q.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Question.class), examId);
    }

    @Override
    public List<Map<String, Object>> findAdminExamQuestions(int examId) {
        String sql = "SELECT q.id, q.question_code, q.content, q.option_a, q.option_b, q.option_c, q.option_d, "
                + "q.correct_answer, q.explanation, q.explanation_detail, q.translation_vi, q.part, q.part_id, q.question_type, "
                + "COALESCE(UPPER(p.skill), CASE "
                + "  WHEN UPPER(q.question_type) = 'SPEAKING' THEN 'SPEAKING' "
                + "  WHEN UPPER(q.question_type) = 'WRITING' THEN 'WRITING' "
                + "  WHEN LOWER(COALESCE(q.part, '')) LIKE 'part 1%' OR LOWER(COALESCE(q.part, '')) LIKE 'part 2%' "
                + "       OR LOWER(COALESCE(q.part, '')) LIKE 'part 3%' OR LOWER(COALESCE(q.part, '')) LIKE 'part 4%' THEN 'LISTENING' "
                + "  ELSE 'READING' END) AS resolved_skill, "
                + "q.topic_id, t.name AS topic_name, q.level_id, lv.name AS level_name, "
                + "q.stimulus_id, q.stimulus_order, s.stimulus_code, s.title AS stimulus_title, s.stimulus_type, "
                + "COALESCE(q.passage_text, s.content_text) AS effective_passage_text, "
                + "COALESCE(q.audio_url, s.audio_url) AS effective_audio_url, "
                + "COALESCE(q.image_url, s.image_url) AS effective_image_url, "
                + "COALESCE(q.transcript_en, s.transcript_en) AS effective_transcript_en, "
                + "COALESCE(q.transcript_vi, s.transcript_vi) AS effective_transcript_vi, "
                + "q.task_number, q.prep_seconds, q.response_seconds, q.play_limit, q.keywords, q.time_note, "
                + "q.sample_answer, q.rubric, q.hide_options_during_test, q.hide_content_during_test, "
                + "q.created_at, eq.order_index "
                + "FROM exams_questions eq "
                + "JOIN questions q ON q.id = eq.question_id "
                + "LEFT JOIN parts p ON p.id = q.part_id "
                + "LEFT JOIN topics t ON t.id = q.topic_id "
                + "LEFT JOIN levels lv ON lv.id = q.level_id "
                + "LEFT JOIN stimuli s ON s.id = q.stimulus_id "
                + "WHERE eq.exam_id = ? "
                + "ORDER BY eq.order_index ASC, q.id ASC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getInt("id"));
            m.put("examId", examId);
            m.put("orderIndex", rs.getInt("order_index"));
            m.put("questionCode", rs.getString("question_code"));
            m.put("content", rs.getString("content"));
            m.put("optionA", rs.getString("option_a"));
            m.put("optionB", rs.getString("option_b"));
            m.put("optionC", rs.getString("option_c"));
            m.put("optionD", rs.getString("option_d"));
            m.put("correctAnswer", rs.getString("correct_answer"));
            m.put("explanation", rs.getString("explanation"));
            m.put("explanationDetail", rs.getString("explanation_detail"));
            m.put("translationVi", rs.getString("translation_vi"));
            m.put("part", rs.getString("part"));
            m.put("partId", rs.getObject("part_id"));
            m.put("questionType", rs.getString("question_type"));
            m.put("skill", rs.getString("resolved_skill"));
            m.put("topicId", rs.getObject("topic_id"));
            m.put("topicName", rs.getString("topic_name"));
            m.put("levelId", rs.getObject("level_id"));
            m.put("levelName", rs.getString("level_name"));
            m.put("stimulusId", rs.getObject("stimulus_id"));
            m.put("stimulusOrder", rs.getObject("stimulus_order"));
            m.put("stimulusCode", rs.getString("stimulus_code"));
            m.put("stimulusTitle", rs.getString("stimulus_title"));
            m.put("stimulusType", rs.getString("stimulus_type"));
            m.put("passageText", rs.getString("effective_passage_text"));
            m.put("audioUrl", rs.getString("effective_audio_url"));
            m.put("imageUrl", rs.getString("effective_image_url"));
            m.put("transcriptEn", rs.getString("effective_transcript_en"));
            m.put("transcriptVi", rs.getString("effective_transcript_vi"));
            m.put("taskNumber", rs.getObject("task_number"));
            m.put("prepSeconds", rs.getObject("prep_seconds"));
            m.put("responseSeconds", rs.getObject("response_seconds"));
            m.put("playLimit", rs.getObject("play_limit"));
            m.put("keywords", rs.getString("keywords"));
            m.put("timeNote", rs.getString("time_note"));
            m.put("sampleAnswer", rs.getString("sample_answer"));
            m.put("rubric", rs.getString("rubric"));
            m.put("hideOptionsDuringTest", rs.getBoolean("hide_options_during_test"));
            m.put("hideContentDuringTest", rs.getBoolean("hide_content_during_test"));
            m.put("createdAt", rs.getTimestamp("created_at"));
            return m;
        }, examId);
    }

    @Override
    public List<Integer> findExamQuestionIds(int examId) {
        return jdbcTemplate.queryForList(
                "SELECT question_id FROM exams_questions WHERE exam_id = ? ORDER BY order_index ASC, question_id ASC",
                Integer.class,
                examId
        );
    }

    @Override
    @Transactional
    public void replaceExamQuestions(int examId, List<Integer> orderedQuestionIds) {
        jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", examId);
        if (orderedQuestionIds == null || orderedQuestionIds.isEmpty()) {
            return;
        }
        String insertSql = "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)";
        int order = 1;
        for (Integer qId : orderedQuestionIds) {
            jdbcTemplate.update(insertSql, examId, qId, order++);
        }
    }

    @Override
    @Transactional
    public void appendQuestionsToExam(int examId, List<Integer> newQuestionIds) {
        if (newQuestionIds == null || newQuestionIds.isEmpty()) {
            return;
        }
        Integer maxOrder = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(order_index), 0) FROM exams_questions WHERE exam_id = ?",
                Integer.class,
                examId
        );
        int order = (maxOrder != null ? maxOrder : 0) + 1;
        String insertSql = "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)";
        for (Integer qId : newQuestionIds) {
            jdbcTemplate.update(insertSql, examId, qId, order++);
        }
    }

    @Override
    @Transactional
    public boolean removeQuestionFromExamAndReindex(int examId, int questionId) {
        int rows = jdbcTemplate.update(
                "DELETE FROM exams_questions WHERE exam_id = ? AND question_id = ?",
                examId,
                questionId
        );
        if (rows <= 0) {
            return false;
        }
        List<Integer> remaining = findExamQuestionIds(examId);
        int order = 1;
        for (Integer qId : remaining) {
            jdbcTemplate.update(
                    "UPDATE exams_questions SET order_index = ? WHERE exam_id = ? AND question_id = ?",
                    order++,
                    examId,
                    qId
            );
        }
        return true;
    }

    @Override
    public Optional<String> getDAPAN(int questionId) {
        String sql = "SELECT correct_answer FROM questions WHERE id = ?";
        try {
            String ans = jdbcTemplate.queryForObject(sql, String.class, questionId);
            return Optional.ofNullable(ans);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    private Integer resolvePartId(Integer explicitPartId, String partCode) {
        if (explicitPartId != null) {
            return explicitPartId;
        }
        if (partCode == null || partCode.isBlank()) {
            return null;
        }
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT id FROM parts WHERE LOWER(code) = ?",
                    Integer.class,
                    partCode.trim().toLowerCase(Locale.ROOT)
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    private String resolveQuestionType(String explicitType, String partCode) {
        if (explicitType != null && !explicitType.isBlank()) {
            return explicitType.trim().toUpperCase(Locale.ROOT);
        }
        if (partCode != null) {
            String lower = partCode.toLowerCase(Locale.ROOT);
            if (lower.contains("speaking")) {
                return "SPEAKING";
            }
            if (lower.contains("writing")) {
                return "WRITING";
            }
        }
        return "MCQ";
    }
}
