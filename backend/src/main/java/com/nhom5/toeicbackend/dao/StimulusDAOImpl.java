package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Stimulus;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class StimulusDAOImpl implements StimulusDAO {

    private final JdbcTemplate jdbcTemplate;

    public StimulusDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<Stimulus> findById(int id) {
        String sql = "SELECT s.*, p.code AS part_code FROM stimuli s LEFT JOIN parts p ON p.id = s.part_id WHERE s.id = ?";
        try {
            Stimulus stimulus = jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Stimulus.class), id);
            return Optional.ofNullable(stimulus);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Stimulus> findByIds(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT s.*, p.code AS part_code FROM stimuli s "
                + "LEFT JOIN parts p ON p.id = s.part_id "
                + "WHERE s.id IN (" + placeholders + ") ORDER BY s.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Stimulus.class), ids.toArray());
    }

    @Override
    public List<Stimulus> findByExamId(int examId) {
        String sql = "SELECT DISTINCT s.*, p.code AS part_code, MIN(eq.order_index) AS min_order "
                + "FROM stimuli s "
                + "JOIN questions q ON q.stimulus_id = s.id "
                + "JOIN exams_questions eq ON eq.question_id = q.id "
                + "LEFT JOIN parts p ON p.id = s.part_id "
                + "WHERE eq.exam_id = ? "
                + "GROUP BY s.id, p.code "
                + "ORDER BY min_order ASC, s.id ASC";
        try {
            return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Stimulus.class), examId);
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    @Override
    public Optional<Stimulus> findByCode(String stimulusCode) {
        if (stimulusCode == null || stimulusCode.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT s.*, p.code AS part_code FROM stimuli s LEFT JOIN parts p ON p.id = s.part_id WHERE LOWER(s.stimulus_code) = ?";
        try {
            Stimulus stimulus = jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(Stimulus.class),
                    stimulusCode.trim().toLowerCase(Locale.ROOT)
            );
            return Optional.ofNullable(stimulus);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Map<String, Object>> findAdminStimuli(
            String search, String skill, Integer partId, String stimulusType, int limit, int offset) {
        List<Object> params = new ArrayList<>();
        String where = buildAdminFilterWhere(search, skill, partId, stimulusType, params);
        String sql = "SELECT s.id, s.stimulus_code, s.part_id, p.code AS part_code, s.skill, s.stimulus_type, "
                + "s.title, s.content_text, s.documents_json, s.translation_vi, s.audio_url, s.image_url, "
                + "s.transcript_en, s.transcript_vi, s.media_asset_id, s.created_at, "
                + "(SELECT COUNT(*) FROM questions q WHERE q.stimulus_id = s.id) AS question_count "
                + "FROM stimuli s "
                + "LEFT JOIN parts p ON p.id = s.part_id "
                + where
                + " ORDER BY s.id DESC LIMIT ? OFFSET ?";
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getInt("id"));
            m.put("stimulusCode", rs.getString("stimulus_code"));
            m.put("partId", rs.getObject("part_id"));
            m.put("partCode", rs.getString("part_code"));
            m.put("skill", rs.getString("skill"));
            m.put("stimulusType", rs.getString("stimulus_type"));
            m.put("title", rs.getString("title"));
            m.put("contentText", rs.getString("content_text"));
            m.put("documentsJson", rs.getString("documents_json"));
            m.put("translationVi", rs.getString("translation_vi"));
            m.put("audioUrl", rs.getString("audio_url"));
            m.put("imageUrl", rs.getString("image_url"));
            m.put("transcriptEn", rs.getString("transcript_en"));
            m.put("transcriptVi", rs.getString("transcript_vi"));
            m.put("mediaAssetId", rs.getObject("media_asset_id"));
            m.put("createdAt", rs.getTimestamp("created_at"));
            m.put("questionCount", rs.getLong("question_count"));
            return m;
        }, params.toArray());
    }

    @Override
    public long countAdminStimuli(String search, String skill, Integer partId, String stimulusType) {
        List<Object> params = new ArrayList<>();
        String where = buildAdminFilterWhere(search, skill, partId, stimulusType, params);
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stimuli s" + where, Long.class, params.toArray());
        return count != null ? count : 0L;
    }

    @Override
    public List<Map<String, Object>> findLinkedQuestions(int stimulusId) {
        String sql = "SELECT q.id, q.question_code, q.content, q.part, q.question_type, q.stimulus_order "
                + "FROM questions q "
                + "WHERE q.stimulus_id = ? "
                + "ORDER BY COALESCE(q.stimulus_order, 999999) ASC, q.id ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getInt("id"));
            m.put("questionCode", rs.getString("question_code"));
            m.put("content", rs.getString("content"));
            m.put("part", rs.getString("part"));
            m.put("questionType", rs.getString("question_type"));
            m.put("stimulusOrder", rs.getObject("stimulus_order"));
            return m;
        }, stimulusId);
    }

    @Override
    public Stimulus save(Stimulus s) {
        String sql = "INSERT INTO stimuli ("
                + "stimulus_code, part_id, skill, stimulus_type, title, content_text, documents_json, "
                + "translation_vi, audio_url, image_url, transcript_en, transcript_vi, media_asset_id"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, s.getStimulusCode());
            ps.setObject(2, s.getPartId());
            ps.setString(3, s.getSkill());
            ps.setString(4, s.getStimulusType());
            ps.setString(5, s.getTitle());
            ps.setString(6, s.getContentText());
            ps.setString(7, s.getDocumentsJson());
            ps.setString(8, s.getTranslationVi());
            ps.setString(9, s.getAudioUrl());
            ps.setString(10, s.getImageUrl());
            ps.setString(11, s.getTranscriptEn());
            ps.setString(12, s.getTranscriptVi());
            ps.setObject(13, s.getMediaAssetId());
            return ps;
        }, keyHolder);
        if (keyHolder.getKeys() != null) {
            keyHolder.getKeys().entrySet().stream()
                    .filter(e -> "id".equalsIgnoreCase(e.getKey()))
                    .map(e -> e.getValue() instanceof Number n ? n.intValue() : null)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(s::setId);
        }
        return s;
    }

    @Override
    public int update(Stimulus s) {
        String sql = "UPDATE stimuli SET "
                + "stimulus_code = ?, part_id = ?, skill = ?, stimulus_type = ?, title = ?, content_text = ?, "
                + "documents_json = ?, translation_vi = ?, audio_url = ?, image_url = ?, "
                + "transcript_en = ?, transcript_vi = ?, media_asset_id = ? "
                + "WHERE id = ?";
        return jdbcTemplate.update(sql,
                s.getStimulusCode(),
                s.getPartId(),
                s.getSkill(),
                s.getStimulusType(),
                s.getTitle(),
                s.getContentText(),
                s.getDocumentsJson(),
                s.getTranslationVi(),
                s.getAudioUrl(),
                s.getImageUrl(),
                s.getTranscriptEn(),
                s.getTranscriptVi(),
                s.getMediaAssetId(),
                s.getId());
    }

    @Override
    public boolean hasLinkedQuestions(int stimulusId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE stimulus_id = ?",
                Integer.class, stimulusId
        );
        return count != null && count > 0;
    }

    @Override
    public int deleteById(int stimulusId) {
        return jdbcTemplate.update("DELETE FROM stimuli WHERE id = ?", stimulusId);
    }

    private String buildAdminFilterWhere(
            String search, String skill, Integer partId, String stimulusType, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (search != null && !search.trim().isEmpty()) {
            String escaped = search.trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            String pattern = "%" + escaped + "%";
            where.append(" AND (LOWER(s.stimulus_code) LIKE ? ESCAPE '!' "
                    + "OR LOWER(COALESCE(s.title, '')) LIKE ? ESCAPE '!' "
                    + "OR LOWER(COALESCE(s.content_text, '')) LIKE ? ESCAPE '!' "
                    + "OR LOWER(s.stimulus_type) LIKE ? ESCAPE '!')");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill)) {
            where.append(" AND UPPER(s.skill) = ?");
            params.add(skill.trim().toUpperCase(Locale.ROOT));
        }
        if (partId != null) {
            where.append(" AND s.part_id = ?");
            params.add(partId);
        }
        if (stimulusType != null && !stimulusType.isBlank() && !"ALL".equalsIgnoreCase(stimulusType)) {
            where.append(" AND UPPER(s.stimulus_type) = ?");
            params.add(stimulusType.trim().toUpperCase(Locale.ROOT));
        }
        return where.toString();
    }
}
