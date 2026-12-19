package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.ExamResult;
import com.nhom5.toeicbackend.model.ExamResultDetail;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class ExamResultDAOImpl implements ExamResultDAO {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public Optional<ExamResult> findById(int id) {
        String sql = "SELECT * FROM exam_results WHERE id = ?";
        try {
            ExamResult res = jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(ExamResult.class), id);
            return Optional.ofNullable(res);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ExamResult> findByUserId(int userId) {
        String sql = "SELECT * FROM exam_results WHERE user_id = ? ORDER BY id DESC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(ExamResult.class), userId);
    }

    @Override
    public List<ExamResult> findByUserIdFiltered(int userId, String examType, String skill) {
        StringBuilder sql = new StringBuilder("SELECT * FROM exam_results WHERE user_id = ?");
        java.util.List<Object> params = new java.util.ArrayList<>();
        params.add(userId);
        if (examType != null && !examType.isBlank() && !"ALL".equalsIgnoreCase(examType.trim())) {
            sql.append(" AND UPPER(exam_type) = ?");
            params.add(examType.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill.trim())) {
            sql.append(" AND UPPER(skill) = ?");
            params.add(skill.trim().toUpperCase(java.util.Locale.ROOT));
        }
        sql.append(" ORDER BY id DESC");
        return jdbcTemplate.query(sql.toString(), new BeanPropertyRowMapper<>(ExamResult.class), params.toArray());
    }

    @Override
    public Optional<ExamResult> findBySubmissionId(int userId, int examId, String submissionId) {
        if (submissionId == null || submissionId.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM exam_results WHERE user_id = ? AND exam_id = ? AND submission_id = ?";
        try {
            ExamResult res = jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(ExamResult.class),
                    userId, examId, submissionId.trim()
            );
            return Optional.ofNullable(res);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ExamResultDetail> findDetailsByResultId(int resultId) {
        String sql = "SELECT id, user_exam_id, questions_id, selected_option, is_correct, is_flagged, response_text, audio_response_url, "
                + "question_type, grading_status, word_count, recording_duration_seconds "
                + "FROM user_exam_details WHERE user_exam_id = ? ORDER BY id ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            ExamResultDetail detail = new ExamResultDetail();
            detail.setId(rs.getInt("id"));
            detail.setResultId(rs.getInt("user_exam_id"));
            detail.setQuestionId(rs.getInt("questions_id"));
            detail.setSelectedAnswer(rs.getString("selected_option"));
            Object isCorrectObj = rs.getObject("is_correct");
            if (isCorrectObj instanceof Number n) {
                detail.setCorrect(n.intValue() == 1);
            } else {
                detail.setCorrect(null);
            }
            detail.setFlagged(rs.getBoolean("is_flagged"));
            detail.setResponseText(rs.getString("response_text"));
            detail.setAudioResponseUrl(rs.getString("audio_response_url"));
            detail.setQuestionType(rs.getString("question_type"));
            detail.setGradingStatus(rs.getString("grading_status"));
            Object wcObj = rs.getObject("word_count");
            if (wcObj instanceof Number n) detail.setWordCount(n.intValue());
            Object rdObj = rs.getObject("recording_duration_seconds");
            if (rdObj instanceof Number n) detail.setRecordingDurationSeconds(n.intValue());
            return detail;
        }, resultId);
    }

    @Override
    public int update(ExamResult res) {
        String sql = "UPDATE exam_results SET score = ?, total_correct = ?, total_questions = ? WHERE id = ?";
        return jdbcTemplate.update(sql, res.getScore(), res.getTotalCorrect(), res.getTotalQuestions(), res.getId());
    }

    @Override
    public int saveAndGetId(ExamResult res) {
        String sql = "INSERT INTO exam_results ("
                + "user_id, exam_id, score, total_correct, total_questions, "
                + "exam_type, status, started_at, duration_seconds, part, topic_id, level_id, submission_id, "
                + "skill, section_mode, selected_parts, correct_listening, total_listening, "
                + "correct_reading, total_reading, listening_toeic_score, reading_toeic_score"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        String examType = res.getExamType() != null ? res.getExamType() : "MOCK";
        String status = res.getStatus() != null ? res.getStatus() : "SUBMITTED";
        String sectionMode = res.getSectionMode() != null ? res.getSectionMode() : "FULL_TEST";

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, res.getUserId());
            ps.setInt(2, res.getExamId());
            ps.setDouble(3, res.getScore());
            ps.setInt(4, res.getTotalCorrect());
            ps.setInt(5, res.getTotalQuestions());
            ps.setString(6, examType);
            ps.setString(7, status);
            ps.setTimestamp(8, res.getStartedAt());
            ps.setObject(9, res.getDurationSeconds());
            ps.setString(10, res.getPart());
            ps.setObject(11, res.getTopicId());
            ps.setObject(12, res.getLevelId());
            ps.setString(13, res.getSubmissionId());
            ps.setString(14, res.getSkill());
            ps.setString(15, sectionMode);
            ps.setString(16, res.getSelectedParts());
            ps.setObject(17, res.getCorrectListening());
            ps.setObject(18, res.getTotalListening());
            ps.setObject(19, res.getCorrectReading());
            ps.setObject(20, res.getTotalReading());
            ps.setObject(21, res.getListeningToeicScore());
            ps.setObject(22, res.getReadingToeicScore());
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKeys() == null ? null : keyHolder.getKeys().entrySet().stream()
                .filter(entry -> "id".equalsIgnoreCase(entry.getKey()))
                .map(entry -> entry.getValue() instanceof Number number ? number : null)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
        return key != null ? key.intValue() : -1;
    }

    @Override
    public void saveExamResultDetail(int resultId, int questionId, String selectedAnswer, boolean isCorrect) {
        saveExamResultDetail(resultId, questionId, selectedAnswer, isCorrect, false, null, null);
    }

    @Override
    public void saveExamResultDetail(int resultId, int questionId, String selectedAnswer, boolean isCorrect,
                                     boolean isFlagged, String responseText, String audioResponseUrl) {
        ExamResultDetail detail = new ExamResultDetail();
        detail.setResultId(resultId);
        detail.setQuestionId(questionId);
        detail.setSelectedAnswer(selectedAnswer);
        detail.setCorrect(isCorrect);
        detail.setFlagged(isFlagged);
        detail.setResponseText(responseText);
        detail.setAudioResponseUrl(audioResponseUrl);
        detail.setQuestionType("MCQ");
        detail.setGradingStatus("GRADED");
        saveExamResultDetail(detail);
    }

    @Override
    public void saveExamResultDetail(ExamResultDetail detail) {
        String sql = "INSERT INTO user_exam_details ("
                + "user_exam_id, questions_id, selected_option, is_correct, is_flagged, response_text, audio_response_url, "
                + "question_type, grading_status, word_count, recording_duration_seconds"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Short isCorrectVal = detail.getCorrectObj() == null ? null : (short) (detail.isCorrect() ? 1 : 0);
        jdbcTemplate.update(
                sql,
                detail.getResultId(),
                detail.getQuestionId(),
                detail.getSelectedAnswer(),
                isCorrectVal,
                detail.isFlagged(),
                detail.getResponseText(),
                detail.getAudioResponseUrl(),
                detail.getQuestionType() != null ? detail.getQuestionType() : "MCQ",
                detail.getGradingStatus() != null ? detail.getGradingStatus() : "GRADED",
                detail.getWordCount(),
                detail.getRecordingDurationSeconds()
        );
    }
}
