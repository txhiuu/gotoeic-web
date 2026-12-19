package com.nhom5.toeicbackend.dao;

import java.time.Instant;
import java.util.Optional;

public interface LoginAttemptDAO {

    record LoginAttemptRecord(String email, int failedAttempts, Instant lockedUntil, Instant updatedAt) {
    }

    Optional<LoginAttemptRecord> findByEmail(String normalizedEmail);

    Optional<LoginAttemptRecord> ensureAndLockByEmail(String normalizedEmail, Instant now);

    void saveOrUpdate(String normalizedEmail, int failedAttempts, Instant lockedUntil, Instant now);

    void deleteByEmail(String normalizedEmail);
}
