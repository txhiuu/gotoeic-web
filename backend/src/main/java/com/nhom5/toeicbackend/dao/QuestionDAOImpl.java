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
import java.util.List;
import java.util.Optional;

@Repository
public class QuestionDAOImpl implements QuestionDAO {

    private final JdbcTemplate jdbcTemplate;

    public QuestionDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Question> getAllQuestions() {
        String sql = "SELECT q.*, (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                + "FROM questions q ORDER BY q.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Question.class));
    }

    @Override
    public Question getQuestionById(int id) {
        String sql = "SELECT q.*, (SELECT MIN(eq.exam_id) FROM exams_questions eq WHERE eq.question_id = q.id) AS exam_id "
                + "FROM questions q WHERE q.id = ?";
        try {
            return jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Question.class), id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    @Override
    @Transactional
    public boolean addQuestion(Question q, int examId) {
        String sql = "INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, audio_url, image_url, topic_id, level_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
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
            ps.setString(9, q.getAudioUrl());
            ps.setString(10, q.getImageUrl());
            ps.setObject(11, q.getTopicId());
            ps.setObject(12, q.getLevelId());
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKeys() == null ? null : keyHolder.getKeys().entrySet().stream()
                .filter(entry -> "id".equalsIgnoreCase(entry.getKey()))
                .map(entry -> entry.getValue() instanceof Number number ? number : null)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (rows == 0 || key == null) {
            throw new IllegalStateException("Không lấy được ID câu hỏi vừa tạo");
        }
        int orderIndex = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(order_index), 0) + 1 FROM exams_questions WHERE exam_id = ?",
                Integer.class,
                examId);
        jdbcTemplate.update(
                "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)",
                examId, key.intValue(), orderIndex);
        return true;
    }

    @Override
    @Transactional
    public boolean updateQuestion(Question q) {
        String sql = "UPDATE questions SET content = ?, option_a = ?, option_b = ?, option_c = ?, option_d = ?, correct_answer = ?, explanation = ?, part = ?, audio_url = ?, image_url = ?, topic_id = ?, level_id = ? WHERE id = ?";
        int rows = jdbcTemplate.update(sql, q.getContent(), q.getOptionA(), q.getOptionB(),
                q.getOptionC(), q.getOptionD(), q.getCorrectAnswer(), q.getExplanation(), q.getPart(),
                q.getAudioUrl(), q.getImageUrl(), q.getTopicId(), q.getLevelId(), q.getId());
        if (rows > 0 && q.getExamId() != null) {
            jdbcTemplate.update("DELETE FROM exams_questions WHERE question_id = ?", q.getId());
            int orderIndex = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(order_index), 0) + 1 FROM exams_questions WHERE exam_id = ?",
                    Integer.class,
                    q.getExamId());
            jdbcTemplate.update(
                    "INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES (?, ?, ?)",
                    q.getExamId(), q.getId(), orderIndex);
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
    public List<Question> getCAUHOI(int examId) {
        // Dùng JOIN để lấy câu hỏi của đề thi từ bảng trung gian
        String sql = "SELECT q.*, eq.exam_id AS exam_id FROM questions q "
                + "JOIN exams_questions eq ON q.id = eq.question_id "
                + "WHERE eq.exam_id = ? ORDER BY eq.order_index ASC, q.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Question.class), examId);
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
}
