package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.WritingSubmission;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class WritingSubmissionDAOImpl implements WritingSubmissionDAO {

    private final JdbcTemplate jdbcTemplate;

    public WritingSubmissionDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public WritingSubmission upsert(WritingSubmission sub) {
        Optional<WritingSubmission> existing = findOne(sub.getUserId(), sub.getExamId(), sub.getAttemptKey(), sub.getQuestionId());
        if (existing.isPresent()) {
            jdbcTemplate.update(
                    "UPDATE writing_submissions SET response_text = ?, word_count = ?, is_draft = ?, updated_at = CURRENT_TIMESTAMP, "
                            + "submitted_at = CASE WHEN ? = FALSE THEN CURRENT_TIMESTAMP ELSE submitted_at END, "
                            + "exam_result_id = COALESCE(?, exam_result_id) WHERE id = ?",
                    sub.getResponseText(),
                    sub.getWordCount() != null ? sub.getWordCount() : 0,
                    Boolean.TRUE.equals(sub.getIsDraft()),
                    Boolean.TRUE.equals(sub.getIsDraft()),
                    sub.getExamResultId(),
                    existing.get().getId()
            );
            return findOne(sub.getUserId(), sub.getExamId(), sub.getAttemptKey(), sub.getQuestionId()).orElse(sub);
        }
        jdbcTemplate.update(
                "INSERT INTO writing_submissions (user_id, exam_id, exam_result_id, question_id, attempt_key, response_text, word_count, is_draft, submitted_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, CASE WHEN ? = FALSE THEN CURRENT_TIMESTAMP ELSE NULL END)",
                sub.getUserId(), sub.getExamId(), sub.getExamResultId(), sub.getQuestionId(), sub.getAttemptKey(),
                sub.getResponseText(), sub.getWordCount() != null ? sub.getWordCount() : 0,
                Boolean.TRUE.equals(sub.getIsDraft()), Boolean.TRUE.equals(sub.getIsDraft())
        );
        return findOne(sub.getUserId(), sub.getExamId(), sub.getAttemptKey(), sub.getQuestionId()).orElse(sub);
    }

    private Optional<WritingSubmission> findOne(int userId, int examId, String attemptKey, int questionId) {
        try {
            WritingSubmission found = jdbcTemplate.queryForObject(
                    "SELECT * FROM writing_submissions WHERE user_id = ? AND exam_id = ? AND attempt_key = ? AND question_id = ?",
                    new BeanPropertyRowMapper<>(WritingSubmission.class),
                    userId, examId, attemptKey, questionId
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<WritingSubmission> findByUserExamAndAttempt(int userId, int examId, String attemptKey) {
        return jdbcTemplate.query(
                "SELECT * FROM writing_submissions WHERE user_id = ? AND exam_id = ? AND attempt_key = ? ORDER BY question_id ASC",
                new BeanPropertyRowMapper<>(WritingSubmission.class),
                userId, examId, attemptKey
        );
    }

    @Override
    public List<WritingSubmission> findByExamResultId(int examResultId) {
        return jdbcTemplate.query(
                "SELECT * FROM writing_submissions WHERE exam_result_id = ? ORDER BY question_id ASC",
                new BeanPropertyRowMapper<>(WritingSubmission.class),
                examResultId
        );
    }

    @Override
    @Transactional
    public void markSubmittedForResult(int userId, int examId, String attemptKey, int questionId, int examResultId, String responseText, int wordCount) {
        WritingSubmission sub = new WritingSubmission();
        sub.setUserId(userId);
        sub.setExamId(examId);
        sub.setExamResultId(examResultId);
        sub.setQuestionId(questionId);
        sub.setAttemptKey(attemptKey);
        sub.setResponseText(responseText);
        sub.setWordCount(wordCount);
        sub.setIsDraft(false);
        upsert(sub);
    }
}
