package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.SpeakingSubmission;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class SpeakingSubmissionDAOImpl implements SpeakingSubmissionDAO {

    private final JdbcTemplate jdbcTemplate;

    public SpeakingSubmissionDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public SpeakingSubmission upsert(SpeakingSubmission sub) {
        Optional<SpeakingSubmission> existing = findOne(sub.getUserId(), sub.getExamId(), sub.getAttemptKey(), sub.getQuestionId());
        if (existing.isPresent()) {
            jdbcTemplate.update(
                    "UPDATE speaking_submissions SET audio_url = ?, storage_file_name = ?, mime_type = ?, file_size = ?, duration_seconds = ?, exam_result_id = COALESCE(exam_result_id, ?), created_at = CURRENT_TIMESTAMP WHERE id = ?",
                    sub.getAudioUrl(), sub.getStorageFileName(), sub.getMimeType(),
                    sub.getFileSize(), sub.getDurationSeconds(), sub.getExamResultId(), existing.get().getId()
            );
            return findById(existing.get().getId()).orElse(sub);
        }
        jdbcTemplate.update(
                "INSERT INTO speaking_submissions (user_id, exam_id, exam_result_id, question_id, attempt_key, audio_url, storage_file_name, mime_type, file_size, duration_seconds) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                sub.getUserId(), sub.getExamId(), sub.getExamResultId(), sub.getQuestionId(), sub.getAttemptKey(),
                sub.getAudioUrl(), sub.getStorageFileName(), sub.getMimeType(),
                sub.getFileSize() != null ? sub.getFileSize() : 0L, sub.getDurationSeconds()
        );
        return findOne(sub.getUserId(), sub.getExamId(), sub.getAttemptKey(), sub.getQuestionId()).orElse(sub);
    }

    private Optional<SpeakingSubmission> findOne(int userId, int examId, String attemptKey, int questionId) {
        try {
            SpeakingSubmission found = jdbcTemplate.queryForObject(
                    "SELECT * FROM speaking_submissions WHERE user_id = ? AND exam_id = ? AND attempt_key = ? AND question_id = ?",
                    new BeanPropertyRowMapper<>(SpeakingSubmission.class),
                    userId, examId, attemptKey, questionId
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    private Optional<SpeakingSubmission> findById(int id) {
        try {
            SpeakingSubmission found = jdbcTemplate.queryForObject(
                    "SELECT * FROM speaking_submissions WHERE id = ?",
                    new BeanPropertyRowMapper<>(SpeakingSubmission.class),
                    id
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<SpeakingSubmission> findByStorageFileName(String storageFileName) {
        if (storageFileName == null || storageFileName.isBlank()) {
            return Optional.empty();
        }
        try {
            SpeakingSubmission found = jdbcTemplate.queryForObject(
                    "SELECT * FROM speaking_submissions WHERE storage_file_name = ?",
                    new BeanPropertyRowMapper<>(SpeakingSubmission.class),
                    storageFileName.trim()
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<SpeakingSubmission> findByUserExamAndAttempt(int userId, int examId, String attemptKey) {
        return jdbcTemplate.query(
                "SELECT * FROM speaking_submissions WHERE user_id = ? AND exam_id = ? AND attempt_key = ? ORDER BY question_id ASC",
                new BeanPropertyRowMapper<>(SpeakingSubmission.class),
                userId, examId, attemptKey
        );
    }

    @Override
    public List<SpeakingSubmission> findByExamResultId(int examResultId) {
        return jdbcTemplate.query(
                "SELECT * FROM speaking_submissions WHERE exam_result_id = ? ORDER BY question_id ASC",
                new BeanPropertyRowMapper<>(SpeakingSubmission.class),
                examResultId
        );
    }

    @Override
    public void attachExamResultId(int userId, int examId, String attemptKey, int questionId, int examResultId) {
        jdbcTemplate.update(
                "UPDATE speaking_submissions SET exam_result_id = ? WHERE user_id = ? AND exam_id = ? AND attempt_key = ? AND question_id = ?",
                examResultId, userId, examId, attemptKey, questionId
        );
    }
}
