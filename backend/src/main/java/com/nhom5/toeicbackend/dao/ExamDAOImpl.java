package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Exam;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ExamDAOImpl implements ExamDAO {

    private final JdbcTemplate jdbcTemplate;

    public ExamDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<Exam> findById(int id) {
        String sql = "SELECT * FROM exams WHERE id = ?";
        try {
            Exam exam = jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Exam.class), id);
            return Optional.ofNullable(exam);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Exam> findAll() {
        String sql = "SELECT * FROM exams ORDER BY id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Exam.class));
    }

    @Override
    public List<Exam> findExamsByUserId(int userId) {
        String sql = "SELECT DISTINCT e.* FROM exams e "
                + "JOIN exam_results er ON e.id = er.exam_id "
                + "WHERE er.user_id = ? ORDER BY e.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Exam.class), userId);
    }

    @Override
    public int save(Exam exam) {
        String sql = "INSERT INTO exams (title, description, duration_minutes) VALUES (?, ?, ?)";
        return jdbcTemplate.update(sql, exam.getTitle(), exam.getDescription(), exam.getDurationMinutes());
    }

    @Override
    public int update(Exam exam) {
        String sql = "UPDATE exams SET title = ?, description = ?, duration_minutes = ? WHERE id = ?";
        return jdbcTemplate.update(sql, exam.getTitle(), exam.getDescription(), exam.getDurationMinutes(), exam.getId());
    }

    @Override
    public int delete(int id) {
        String sql = "DELETE FROM exams WHERE id = ?";
        return jdbcTemplate.update(sql, id);
    }
}

