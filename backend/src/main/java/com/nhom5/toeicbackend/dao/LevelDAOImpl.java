package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Level;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Repository
public class LevelDAOImpl implements LevelDAO {

    private final JdbcTemplate jdbcTemplate;

    public LevelDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Level> findAll() {
        String sql = "SELECT * FROM levels ORDER BY sort_order ASC, id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Level.class));
    }

    @Override
    public Optional<Level> findById(int id) {
        String sql = "SELECT * FROM levels WHERE id = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Level.class), id));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Level> findByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM levels WHERE LOWER(name) = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(Level.class),
                    name.trim().toLowerCase(Locale.ROOT)
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Map<String, Object>> findAllWithUsageCounts() {
        String sql = "SELECT l.id, l.name, l.description, l.sort_order, "
                + "(SELECT COUNT(*) FROM questions q WHERE q.level_id = l.id) AS question_count "
                + "FROM levels l ORDER BY l.sort_order ASC, l.id ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("name", rs.getString("name"));
            map.put("description", rs.getString("description"));
            map.put("sortOrder", rs.getInt("sort_order"));
            long qCount = rs.getLong("question_count");
            map.put("questionCount", qCount);
            map.put("inUse", qCount > 0);
            return map;
        });
    }

    @Override
    public Level save(Level level) {
        String sql = "INSERT INTO levels (name, description, sort_order) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, level.getName());
            ps.setString(2, level.getDescription());
            ps.setObject(3, level.getSortOrder() != null ? level.getSortOrder() : 0);
            return ps;
        }, keyHolder);
        if (keyHolder.getKeys() != null) {
            keyHolder.getKeys().entrySet().stream()
                    .filter(e -> "id".equalsIgnoreCase(e.getKey()))
                    .map(e -> e.getValue() instanceof Number n ? n.intValue() : null)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(level::setId);
        }
        return level;
    }

    @Override
    public int update(Level level) {
        return jdbcTemplate.update(
                "UPDATE levels SET name = ?, description = ?, sort_order = ? WHERE id = ?",
                level.getName(),
                level.getDescription(),
                level.getSortOrder() != null ? level.getSortOrder() : 0,
                level.getId()
        );
    }

    @Override
    public boolean hasReferences(int levelId) {
        Integer qCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE level_id = ?", Integer.class, levelId);
        if (qCount != null && qCount > 0) {
            return true;
        }
        Integer rCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE level_id = ?", Integer.class, levelId);
        return rCount != null && rCount > 0;
    }

    @Override
    public int deleteById(int levelId) {
        return jdbcTemplate.update("DELETE FROM levels WHERE id = ?", levelId);
    }
}
