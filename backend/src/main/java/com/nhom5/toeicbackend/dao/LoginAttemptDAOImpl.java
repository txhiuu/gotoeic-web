package com.nhom5.toeicbackend.dao;

import jakarta.annotation.PostConstruct;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

@Repository
public class LoginAttemptDAOImpl implements LoginAttemptDAO {

    private static final RowMapper<LoginAttemptRecord> RECORD_MAPPER = (rs, rowNum) -> {
        Timestamp lockedTs = rs.getTimestamp("locked_until");
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        return new LoginAttemptRecord(
                rs.getString("email"),
                rs.getInt("failed_attempts"),
                lockedTs != null ? lockedTs.toInstant() : null,
                updatedTs != null ? updatedTs.toInstant() : null
        );
    };

    private final JdbcTemplate jdbcTemplate;

    public LoginAttemptDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureTableExists() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS login_attempts (
                    email VARCHAR(255) PRIMARY KEY,
                    failed_attempts INTEGER NOT NULL DEFAULT 0,
                    locked_until TIMESTAMP NULL,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """);
    }

    @Override
    public Optional<LoginAttemptRecord> findByEmail(String normalizedEmail) {
        String sql = "SELECT email, failed_attempts, locked_until, updated_at FROM login_attempts WHERE email = ?";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, RECORD_MAPPER, normalizedEmail));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<LoginAttemptRecord> ensureAndLockByEmail(String normalizedEmail, Instant now) {
        Timestamp nowTs = Timestamp.from(now);
        // ON CONFLICT DO NOTHING tránh DuplicateKey làm aborted transaction trong PostgreSQL
        jdbcTemplate.update(
                "INSERT INTO login_attempts (email, failed_attempts, locked_until, updated_at) VALUES (?, 0, NULL, ?) ON CONFLICT DO NOTHING",
                normalizedEmail, nowTs
        );
        String lockSql = "SELECT email, failed_attempts, locked_until, updated_at FROM login_attempts WHERE email = ? FOR UPDATE";
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(lockSql, RECORD_MAPPER, normalizedEmail));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public void saveOrUpdate(String normalizedEmail, int failedAttempts, Instant lockedUntil, Instant now) {
        Timestamp lockedTs = lockedUntil != null ? Timestamp.from(lockedUntil) : null;
        Timestamp nowTs = Timestamp.from(now);
        int updated = jdbcTemplate.update(
                "UPDATE login_attempts SET failed_attempts = ?, locked_until = ?, updated_at = ? WHERE email = ?",
                failedAttempts, lockedTs, nowTs, normalizedEmail
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    "INSERT INTO login_attempts (email, failed_attempts, locked_until, updated_at) VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING",
                    normalizedEmail, failedAttempts, lockedTs, nowTs
            );
        }
    }

    @Override
    public void deleteByEmail(String normalizedEmail) {
        jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", normalizedEmail);
    }
}
