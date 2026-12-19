package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Part;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Repository
public class PartDAOImpl implements PartDAO {

    private final JdbcTemplate jdbcTemplate;

    public PartDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Part> findAll() {
        String sql = "SELECT * FROM parts ORDER BY sort_order ASC, id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Part.class));
    }

    @Override
    public Optional<Part> findById(int id) {
        String sql = "SELECT * FROM parts WHERE id = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Part.class), id));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Part> findByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM parts WHERE LOWER(code) = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(Part.class),
                    code.trim().toLowerCase(Locale.ROOT)
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Part> findBySkill(String skill) {
        if (skill == null) {
            return List.of();
        }
        String sql = "SELECT * FROM parts WHERE UPPER(skill) = ? ORDER BY sort_order ASC, id ASC";
        return jdbcTemplate.query(
                sql,
                new BeanPropertyRowMapper<>(Part.class),
                skill.trim().toUpperCase(Locale.ROOT)
        );
    }

    @Override
    public List<Map<String, Object>> findAllWithUsageCounts() {
        String sql = "SELECT p.id, p.code, p.name, p.skill, p.description, p.default_question_count, p.sort_order, "
                + "(SELECT COUNT(*) FROM questions q WHERE q.part_id = p.id OR LOWER(q.part) = LOWER(p.code)) AS question_count, "
                + "(SELECT COUNT(*) FROM stimuli s WHERE s.part_id = p.id) AS stimulus_count "
                + "FROM parts p ORDER BY p.sort_order ASC, p.id ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("code", rs.getString("code"));
            map.put("name", rs.getString("name"));
            map.put("skill", rs.getString("skill"));
            map.put("description", rs.getString("description"));
            map.put("defaultQuestionCount", rs.getInt("default_question_count"));
            map.put("sortOrder", rs.getInt("sort_order"));
            long qCount = rs.getLong("question_count");
            long sCount = rs.getLong("stimulus_count");
            map.put("questionCount", qCount);
            map.put("stimulusCount", sCount);
            map.put("inUse", qCount > 0 || sCount > 0);
            return map;
        });
    }

    @Override
    public Part save(Part part) {
        String sql = "INSERT INTO parts (code, name, skill, description, default_question_count, sort_order) VALUES (?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, part.getCode());
            ps.setString(2, part.getName());
            ps.setString(3, part.getSkill());
            ps.setString(4, part.getDescription());
            ps.setObject(5, part.getDefaultQuestionCount() != null ? part.getDefaultQuestionCount() : 0);
            ps.setObject(6, part.getSortOrder() != null ? part.getSortOrder() : 0);
            return ps;
        }, keyHolder);
        if (keyHolder.getKeys() != null) {
            keyHolder.getKeys().entrySet().stream()
                    .filter(e -> "id".equalsIgnoreCase(e.getKey()))
                    .map(e -> e.getValue() instanceof Number n ? n.intValue() : null)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(part::setId);
        }
        return part;
    }

    @Override
    @Transactional
    public int update(Part part, String previousCode) {
        String sql = "UPDATE parts SET code = ?, name = ?, skill = ?, description = ?, default_question_count = ?, sort_order = ? WHERE id = ?";
        int rows = jdbcTemplate.update(sql,
                part.getCode(),
                part.getName(),
                part.getSkill(),
                part.getDescription(),
                part.getDefaultQuestionCount() != null ? part.getDefaultQuestionCount() : 0,
                part.getSortOrder() != null ? part.getSortOrder() : 0,
                part.getId());
        if (rows > 0 && previousCode != null && !previousCode.equals(part.getCode())) {
            jdbcTemplate.update(
                    "UPDATE questions SET part = ? WHERE part_id = ? OR LOWER(part) = LOWER(?)",
                    part.getCode(), part.getId(), previousCode
            );
        }
        return rows;
    }

    @Override
    public boolean hasReferences(int partId) {
        Integer qCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM questions q WHERE q.part_id = ? "
                        + "OR LOWER(q.part) = LOWER((SELECT code FROM parts WHERE id = ?))",
                Integer.class, partId, partId
        );
        if (qCount != null && qCount > 0) {
            return true;
        }
        Integer sCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stimuli WHERE part_id = ?",
                Integer.class, partId
        );
        return sCount != null && sCount > 0;
    }

    @Override
    public int deleteById(int partId) {
        return jdbcTemplate.update("DELETE FROM parts WHERE id = ?", partId);
    }
}
