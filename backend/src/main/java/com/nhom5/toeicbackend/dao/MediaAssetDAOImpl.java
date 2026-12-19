package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.MediaAsset;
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
public class MediaAssetDAOImpl implements MediaAssetDAO {

    private final JdbcTemplate jdbcTemplate;

    public MediaAssetDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public MediaAsset save(MediaAsset asset) {
        String sql = "INSERT INTO media_assets (asset_code, media_type, file_path, mime_type, file_size, duration_seconds, alt_text, uploaded_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, asset.getAssetCode());
            ps.setString(2, asset.getMediaType());
            ps.setString(3, asset.getFilePath());
            ps.setString(4, asset.getMimeType());
            ps.setObject(5, asset.getFileSize());
            ps.setObject(6, asset.getDurationSeconds());
            ps.setString(7, asset.getAltText());
            ps.setObject(8, asset.getUploadedBy());
            return ps;
        }, keyHolder);
        if (keyHolder.getKeys() != null) {
            keyHolder.getKeys().entrySet().stream()
                    .filter(e -> "id".equalsIgnoreCase(e.getKey()))
                    .map(e -> e.getValue() instanceof Number n ? n.intValue() : null)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(asset::setId);
        }
        return asset;
    }

    @Override
    public Optional<MediaAsset> findById(int id) {
        try {
            MediaAsset found = jdbcTemplate.queryForObject(
                    "SELECT * FROM media_assets WHERE id = ?",
                    new BeanPropertyRowMapper<>(MediaAsset.class),
                    id
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<MediaAsset> findByAssetCode(String assetCode) {
        if (assetCode == null || assetCode.isBlank()) {
            return Optional.empty();
        }
        try {
            MediaAsset found = jdbcTemplate.queryForObject(
                    "SELECT * FROM media_assets WHERE LOWER(asset_code) = ?",
                    new BeanPropertyRowMapper<>(MediaAsset.class),
                    assetCode.trim().toLowerCase(Locale.ROOT)
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<MediaAsset> findByFilePath(String filePath) {
        if (filePath == null) return Optional.empty();
        try {
            MediaAsset found = jdbcTemplate.queryForObject(
                    "SELECT * FROM media_assets WHERE file_path = ?",
                    new BeanPropertyRowMapper<>(MediaAsset.class),
                    filePath
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Map<String, Object>> findAdminMediaAssets(String search, String mediaType, int limit, int offset) {
        List<Object> params = new ArrayList<>();
        String where = buildFilterWhere(search, mediaType, params);
        String sql = "SELECT m.id, m.asset_code, m.media_type, m.file_path, m.mime_type, m.file_size, "
                + "m.duration_seconds, m.alt_text, m.uploaded_by, m.created_at, "
                + "((SELECT COUNT(*) FROM questions q WHERE q.audio_url = m.file_path OR q.image_url = m.file_path) "
                + " + (SELECT COUNT(*) FROM stimuli s WHERE s.media_asset_id = m.id OR s.audio_url = m.file_path OR s.image_url = m.file_path)) AS ref_count "
                + "FROM media_assets m"
                + where
                + " ORDER BY m.id DESC LIMIT ? OFFSET ?";
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("assetCode", rs.getString("asset_code"));
            map.put("mediaType", rs.getString("media_type"));
            map.put("filePath", rs.getString("file_path"));
            map.put("mimeType", rs.getString("mime_type"));
            map.put("fileSize", rs.getObject("file_size"));
            map.put("durationSeconds", rs.getObject("duration_seconds"));
            map.put("altText", rs.getString("alt_text"));
            map.put("uploadedBy", rs.getObject("uploaded_by"));
            map.put("createdAt", rs.getTimestamp("created_at"));
            long refCount = rs.getLong("ref_count");
            map.put("referenceCount", refCount);
            map.put("inUse", refCount > 0);
            String path = rs.getString("file_path");
            map.put("isManagedUpload", path != null && path.startsWith("/api/media/files/"));
            return map;
        }, params.toArray());
    }

    @Override
    public long countAdminMediaAssets(String search, String mediaType) {
        List<Object> params = new ArrayList<>();
        String where = buildFilterWhere(search, mediaType, params);
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM media_assets m" + where, Long.class, params.toArray());
        return count != null ? count : 0L;
    }

    @Override
    public long countReferences(int mediaId, String filePath) {
        Long qRefs = filePath == null ? 0L : jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM questions WHERE audio_url = ? OR image_url = ?",
                Long.class, filePath, filePath
        );
        Long sRefs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stimuli WHERE media_asset_id = ? OR audio_url = ? OR image_url = ?",
                Long.class, mediaId, filePath, filePath
        );
        return (qRefs != null ? qRefs : 0L) + (sRefs != null ? sRefs : 0L);
    }

    @Override
    public int updateAsset(MediaAsset asset) {
        String sql = "UPDATE media_assets SET media_type = ?, file_path = ?, mime_type = ?, "
                + "file_size = ?, duration_seconds = ?, alt_text = ? WHERE id = ?";
        return jdbcTemplate.update(sql,
                asset.getMediaType(),
                asset.getFilePath(),
                asset.getMimeType(),
                asset.getFileSize(),
                asset.getDurationSeconds(),
                asset.getAltText(),
                asset.getId());
    }

    @Override
    public void replaceFilePathReferences(String oldPath, String newPath) {
        if (oldPath == null || newPath == null || oldPath.equals(newPath)) {
            return;
        }
        jdbcTemplate.update("UPDATE questions SET audio_url = ? WHERE audio_url = ?", newPath, oldPath);
        jdbcTemplate.update("UPDATE questions SET image_url = ? WHERE image_url = ?", newPath, oldPath);
        jdbcTemplate.update("UPDATE stimuli SET audio_url = ? WHERE audio_url = ?", newPath, oldPath);
        jdbcTemplate.update("UPDATE stimuli SET image_url = ? WHERE image_url = ?", newPath, oldPath);
    }

    @Override
    public long countOtherAssetsWithFilePath(int excludeId, String filePath) {
        if (filePath == null) {
            return 0L;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM media_assets WHERE file_path = ? AND id <> ?",
                Long.class, filePath, excludeId
        );
        return count != null ? count : 0L;
    }

    @Override
    public int deleteById(int id) {
        return jdbcTemplate.update("DELETE FROM media_assets WHERE id = ?", id);
    }

    private String buildFilterWhere(String search, String mediaType, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (search != null && !search.trim().isEmpty()) {
            String escaped = search.trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            String pattern = "%" + escaped + "%";
            where.append(" AND (LOWER(COALESCE(m.asset_code, '')) LIKE ? ESCAPE '!' "
                    + "OR LOWER(m.file_path) LIKE ? ESCAPE '!' "
                    + "OR LOWER(COALESCE(m.alt_text, '')) LIKE ? ESCAPE '!')");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (mediaType != null && !mediaType.isBlank() && !"ALL".equalsIgnoreCase(mediaType)) {
            where.append(" AND UPPER(m.media_type) = ?");
            params.add(mediaType.trim().toUpperCase(Locale.ROOT));
        }
        return where.toString();
    }
}
