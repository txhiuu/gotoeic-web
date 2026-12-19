package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.User;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Repository
public class UserDAOImpl implements UserDAO {

    private static final Pattern BCRYPT_HASH_PATTERN =
            Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    @Autowired
    private JdbcTemplate jdbcTemplate; // Bắt buộc phải có JdbcTemplate, không dùng required=false

    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Autowired(required = false)
    public void setPasswordEncoder(PasswordEncoder passwordEncoder) {
        if (passwordEncoder != null) {
            this.passwordEncoder = passwordEncoder;
        }
    }

    private final RowMapper<User> userRowMapper = (rs, rowNum) -> new User(
            rs.getInt("id"),
            rs.getString("email"),
            rs.getString("password"),
            rs.getString("full_name"),
            rs.getString("role"),
            rs.getBoolean("is_active"),
            rs.getTimestamp("created_at"));

    private final RowMapper<User> safeUserRowMapper = (rs, rowNum) -> new User(
            rs.getInt("id"),
            rs.getString("email"),
            null,
            rs.getString("full_name"),
            rs.getString("role"),
            rs.getBoolean("is_active"),
            rs.getTimestamp("created_at"));

    @Override
    public boolean checkLogin(String email, String password) {
        if (email == null || password == null) {
            return false;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String sql = "SELECT password FROM users WHERE LOWER(email) = ?";
        String storedPassword;
        try {
            storedPassword = jdbcTemplate.queryForObject(sql, String.class, normalizedEmail);
        } catch (EmptyResultDataAccessException e) {
            return false;
        }

        if (storedPassword.startsWith("$2")) {
            return BCRYPT_HASH_PATTERN.matcher(storedPassword).matches()
                    && passwordEncoder.matches(password, storedPassword);
        }

        if (!storedPassword.equals(password)) {
            return false;
        }

        String updateSql = "UPDATE users SET password = ? WHERE LOWER(email) = ? AND password = ?";
        return jdbcTemplate.update(updateSql, passwordEncoder.encode(password), normalizedEmail, storedPassword) > 0;
    }

    @Override
    public boolean registerUser(String email, String password, String fullName) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        // 1. Kiểm tra xem email đã tồn tại chưa (không phân biệt hoa/thường)
        String checkSql = "SELECT COUNT(*) FROM users WHERE LOWER(email) = ?";
        Integer count = jdbcTemplate.queryForObject(checkSql, Integer.class, normalizedEmail);

        if (count != null && count > 0) {
            return false; // Email đã tồn tại
        }

        // 2. Insert vào DB (Bổ sung is_active và created_at để tránh lỗi NOT NULL)
        String insertSql = "INSERT INTO users (email, password, full_name, role, is_active, created_at) VALUES (?, ?, ?, 'STUDENT', true, CURRENT_TIMESTAMP)";
        try {
            int rowsAffected = jdbcTemplate.update(insertSql, normalizedEmail, passwordEncoder.encode(password), fullName);
            return rowsAffected > 0;
        } catch (DataIntegrityViolationException ex) {
            return false;
        }
    }

    @Override
    public Optional<User> getNGUOIDUNG(String email) {
        if (email == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM users WHERE LOWER(email) = ?";
        try {
            User user = jdbcTemplate.queryForObject(sql, userRowMapper, email.trim().toLowerCase(Locale.ROOT));
            return Optional.ofNullable(user);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<User> findById(int id) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try {
            User user = jdbcTemplate.queryForObject(sql, userRowMapper, id);
            return Optional.ofNullable(user);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<User> findAll() {
        String sql = "SELECT * FROM users ORDER BY id ASC";
        return jdbcTemplate.query(sql, userRowMapper);
    }

    @Override
    public List<User> findAdminUsers(String search, String role, Boolean isActive, int limit, int offset) {
        List<Object> params = new ArrayList<>();
        String whereClause = buildAdminFilterWhere(search, role, isActive, params);
        String sql = "SELECT id, email, full_name, role, is_active, created_at FROM users"
                + whereClause
                + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?";
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql, safeUserRowMapper, params.toArray());
    }

    @Override
    public long countAdminUsers(String search, String role, Boolean isActive) {
        List<Object> params = new ArrayList<>();
        String whereClause = buildAdminFilterWhere(search, role, isActive, params);
        String sql = "SELECT COUNT(*) FROM users" + whereClause;
        Long count = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
        return count != null ? count : 0L;
    }

    @Override
    public Map<String, Long> getAdminUserSummary() {
        String sql = "SELECT "
                + "COUNT(*) AS total_users, "
                + "COALESCE(SUM(CASE WHEN is_active = TRUE THEN 1 ELSE 0 END), 0) AS active_users, "
                + "COALESCE(SUM(CASE WHEN is_active = FALSE THEN 1 ELSE 0 END), 0) AS inactive_users, "
                + "COALESCE(SUM(CASE WHEN UPPER(role) = 'ADMIN' AND is_active = TRUE THEN 1 ELSE 0 END), 0) AS active_admins, "
                + "COALESCE(SUM(CASE WHEN UPPER(role) = 'STUDENT' THEN 1 ELSE 0 END), 0) AS student_users "
                + "FROM users";
        return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
            Map<String, Long> summary = new LinkedHashMap<>();
            summary.put("totalUsers", rs.getLong("total_users"));
            summary.put("activeUsers", rs.getLong("active_users"));
            summary.put("inactiveUsers", rs.getLong("inactive_users"));
            summary.put("activeAdmins", rs.getLong("active_admins"));
            summary.put("studentUsers", rs.getLong("student_users"));
            return summary;
        });
    }

    @Override
    @Transactional
    public int updateActiveStatus(int id, boolean isActive) {
        if (isActive) {
            return jdbcTemplate.update("UPDATE users SET is_active = TRUE WHERE id = ?", id);
        }
        // Khóa hàng ADMIN theo thứ tự ID cố định để chống race condition (write skew) dưới READ COMMITTED
        jdbcTemplate.queryForList(
                "SELECT id FROM users WHERE UPPER(role) = 'ADMIN' ORDER BY id ASC FOR UPDATE",
                Integer.class
        );
        // Chặn nguyên tử ở tầng CSDL để không thể khóa Quản trị viên hoạt động cuối cùng
        String sql = "UPDATE users SET is_active = FALSE "
                + "WHERE id = ? "
                + "  AND (UPPER(role) <> 'ADMIN' "
                + "       OR (SELECT COUNT(*) FROM users WHERE UPPER(role) = 'ADMIN' AND is_active = TRUE AND id <> ?) >= 1)";
        return jdbcTemplate.update(sql, id, id);
    }

    private String buildAdminFilterWhere(String search, String role, Boolean isActive, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (search != null && !search.trim().isEmpty()) {
            String escaped = search.trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!")
                    .replace("%", "!%")
                    .replace("_", "!_");
            String pattern = "%" + escaped + "%";
            where.append(" AND (LOWER(email) LIKE ? ESCAPE '!' OR LOWER(full_name) LIKE ? ESCAPE '!')");
            params.add(pattern);
            params.add(pattern);
        }
        if (role != null && !role.trim().isEmpty()) {
            where.append(" AND UPPER(role) = ?");
            params.add(role.trim().toUpperCase(Locale.ROOT));
        }
        if (isActive != null) {
            where.append(" AND is_active = ?");
            params.add(isActive);
        }
        return where.toString();
    }

    @Override
    public int save(User user) {
        String sql = "INSERT INTO users (email, password, full_name, role, is_active, created_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)";
        String normalizedEmail = user.getEmail() != null ? user.getEmail().trim().toLowerCase(Locale.ROOT) : null;
        return jdbcTemplate.update(sql, normalizedEmail, passwordEncoder.encode(user.getPassword()), user.getFullName(), user.getRole(), user.getIsActive());
    }

    @Override
    public int update(User user) {
        String sql = "UPDATE users SET full_name = ?, role = ?, is_active = ? WHERE id = ?";
        return jdbcTemplate.update(sql, user.getFullName(), user.getRole(), user.getIsActive(), user.getId());
    }

    @Override
    public int updateProfile(int id, String fullName) {
        String sql = "UPDATE users SET full_name = ? WHERE id = ?";
        return jdbcTemplate.update(sql, fullName, id);
    }

    @Override
    public int updatePassword(int id, String rawNewPassword) {
        String sql = "UPDATE users SET password = ? WHERE id = ?";
        return jdbcTemplate.update(sql, passwordEncoder.encode(rawNewPassword), id);
    }

    @Override
    public int saveResetToken(int id, String resetTokenHash, Timestamp expiresAt) {
        String sql = "UPDATE users SET reset_token = ?, reset_token_expires_at = ? WHERE id = ?";
        return jdbcTemplate.update(sql, resetTokenHash, expiresAt, id);
    }

    @Override
    public Optional<User> findByResetTokenHash(String resetTokenHash) {
        if (resetTokenHash == null || resetTokenHash.isEmpty()) {
            return Optional.empty();
        }
        String sql = "SELECT id, email, password, full_name, role, is_active, created_at, reset_token, reset_token_expires_at "
                + "FROM users WHERE reset_token = ?";
        try {
            User user = jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                User mapped = userRowMapper.mapRow(rs, rowNum);
                if (mapped != null) {
                    mapped.setResetToken(rs.getString("reset_token"));
                    mapped.setResetTokenExpiresAt(rs.getTimestamp("reset_token_expires_at"));
                }
                return mapped;
            }, resetTokenHash);
            return Optional.ofNullable(user);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public boolean consumeResetTokenAndUpdatePassword(String resetTokenHash, String rawNewPassword, Timestamp now) {
        if (resetTokenHash == null || resetTokenHash.isEmpty() || rawNewPassword == null || now == null) {
            return false;
        }
        String sql = "UPDATE users "
                + "SET password = ?, reset_token = NULL, reset_token_expires_at = NULL "
                + "WHERE reset_token = ? "
                + "  AND reset_token_expires_at IS NOT NULL "
                + "  AND reset_token_expires_at > ? "
                + "  AND is_active = TRUE";
        int updated = jdbcTemplate.update(sql, passwordEncoder.encode(rawNewPassword), resetTokenHash, now);
        return updated == 1;
    }

    @Override
    public int delete(int id) {
        String sql = "DELETE FROM users WHERE id = ?";
        return jdbcTemplate.update(sql, id);
    }
}