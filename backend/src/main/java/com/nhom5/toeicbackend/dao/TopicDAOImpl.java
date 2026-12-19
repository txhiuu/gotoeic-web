package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Topic;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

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
public class TopicDAOImpl implements TopicDAO {

    private final JdbcTemplate jdbcTemplate;

    public TopicDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Topic> findAll() {
        String sql = "SELECT * FROM topics ORDER BY id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Topic.class));
    }

    @Override
    public Optional<Topic> findById(int id) {
        String sql = "SELECT * FROM topics WHERE id = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Topic.class), id));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Topic> findByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM topics WHERE LOWER(name) = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(Topic.class),
                    name.trim().toLowerCase(Locale.ROOT)
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Map<String, Object>> findAllWithUsageCounts(String search) {
        StringBuilder sql = new StringBuilder(
                "SELECT t.id, t.name, t.description, "
                        + "(SELECT COUNT(*) FROM questions q WHERE q.topic_id = t.id) AS question_count "
                        + "FROM topics t WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (search != null && !search.trim().isEmpty()) {
            String escaped = search.trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            String pattern = "%" + escaped + "%";
            sql.append(" AND (LOWER(t.name) LIKE ? ESCAPE '!' OR LOWER(COALESCE(t.description, '')) LIKE ? ESCAPE '!')");
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY t.id ASC");
        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("name", rs.getString("name"));
            map.put("description", rs.getString("description"));
            long qCount = rs.getLong("question_count");
            map.put("questionCount", qCount);
            map.put("inUse", qCount > 0);
            return map;
        }, params.toArray());
    }

    @Override
    public Topic save(Topic topic) {
        String sql = "INSERT INTO topics (name, description) VALUES (?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, topic.getName());
            ps.setString(2, topic.getDescription());
            return ps;
        }, keyHolder);
        if (keyHolder.getKeys() != null) {
            keyHolder.getKeys().entrySet().stream()
                    .filter(e -> "id".equalsIgnoreCase(e.getKey()))
                    .map(e -> e.getValue() instanceof Number n ? n.intValue() : null)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(topic::setId);
        }
        return topic;
    }

    @Override
    public int update(Topic topic) {
        return jdbcTemplate.update(
                "UPDATE topics SET name = ?, description = ? WHERE id = ?",
                topic.getName(), topic.getDescription(), topic.getId()
        );
    }

    @Override
    public boolean hasReferences(int topicId) {
        Integer qCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE topic_id = ?", Integer.class, topicId);
        if (qCount != null && qCount > 0) {
            return true;
        }
        Integer rCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE topic_id = ?", Integer.class, topicId);
        return rCount != null && rCount > 0;
    }

    @Override
    public int deleteById(int topicId) {
        return jdbcTemplate.update("DELETE FROM topics WHERE id = ?", topicId);
    }
}
