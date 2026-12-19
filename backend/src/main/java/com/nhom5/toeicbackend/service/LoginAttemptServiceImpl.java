package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dao.LoginAttemptDAO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptServiceImpl implements LoginAttemptService {

    public static final int DEFAULT_MAX_FAILED_ATTEMPTS = 3;
    public static final long DEFAULT_LOCK_DURATION_SECONDS = 300L;

    private final LoginAttemptDAO loginAttemptDAO;
    private final Clock clock;
    private final int maxFailedAttempts;
    private final long lockDurationSeconds;
    private final ConcurrentHashMap<String, Object> emailMonitors = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptServiceImpl(
            LoginAttemptDAO loginAttemptDAO,
            Clock clock,
            @Value("${app.auth.max-failed-attempts:3}") int maxFailedAttempts,
            @Value("${app.auth.lock-duration-seconds:300}") long lockDurationSeconds) {
        this.loginAttemptDAO = loginAttemptDAO;
        this.clock = clock;
        this.maxFailedAttempts = maxFailedAttempts > 0 ? maxFailedAttempts : DEFAULT_MAX_FAILED_ATTEMPTS;
        this.lockDurationSeconds = lockDurationSeconds > 0 ? lockDurationSeconds : DEFAULT_LOCK_DURATION_SECONDS;
    }

    @Override
    @Transactional
    public AttemptStatus checkLockStatus(String normalizedEmail) {
        synchronized (monitorFor(normalizedEmail)) {
            Optional<LoginAttemptDAO.LoginAttemptRecord> opt = loginAttemptDAO.findByEmail(normalizedEmail);
            if (opt.isEmpty()) {
                return new AttemptStatus(false, 0, maxFailedAttempts, 0);
            }

            LoginAttemptDAO.LoginAttemptRecord record = opt.get();
            Instant now = clock.instant();
            if (record.lockedUntil() != null) {
                if (record.lockedUntil().isAfter(now)) {
                    long remainingSeconds = Math.max(1L, Duration.between(now, record.lockedUntil()).toSeconds());
                    return new AttemptStatus(true, record.failedAttempts(), 0, remainingSeconds);
                }
                loginAttemptDAO.deleteByEmail(normalizedEmail);
                return new AttemptStatus(false, 0, maxFailedAttempts, 0);
            }

            int attempts = Math.max(0, record.failedAttempts());
            int remaining = Math.max(0, maxFailedAttempts - attempts);
            return new AttemptStatus(false, attempts, remaining, 0);
        }
    }

    @Override
    @Transactional
    public AttemptStatus recordFailedAttempt(String normalizedEmail) {
        synchronized (monitorFor(normalizedEmail)) {
            Instant now = clock.instant();
            Optional<LoginAttemptDAO.LoginAttemptRecord> opt = loginAttemptDAO.ensureAndLockByEmail(normalizedEmail, now);

            int currentAttempts = 0;
            if (opt.isPresent()) {
                LoginAttemptDAO.LoginAttemptRecord existing = opt.get();
                if (existing.lockedUntil() != null && existing.lockedUntil().isAfter(now)) {
                    long remainingSeconds = Math.max(1L, Duration.between(now, existing.lockedUntil()).toSeconds());
                    return new AttemptStatus(true, existing.failedAttempts(), 0, remainingSeconds);
                }
                if (existing.lockedUntil() == null) {
                    currentAttempts = existing.failedAttempts();
                }
            }

            int nextAttempts = currentAttempts + 1;
            if (nextAttempts >= maxFailedAttempts) {
                Instant lockedUntil = now.plusSeconds(lockDurationSeconds);
                loginAttemptDAO.saveOrUpdate(normalizedEmail, nextAttempts, lockedUntil, now);
                return new AttemptStatus(true, nextAttempts, 0, lockDurationSeconds);
            }

            loginAttemptDAO.saveOrUpdate(normalizedEmail, nextAttempts, null, now);
            return new AttemptStatus(false, nextAttempts, maxFailedAttempts - nextAttempts, 0);
        }
    }

    @Override
    @Transactional
    public void recordSuccessfulLogin(String normalizedEmail) {
        synchronized (monitorFor(normalizedEmail)) {
            loginAttemptDAO.deleteByEmail(normalizedEmail);
        }
    }

    private Object monitorFor(String normalizedEmail) {
        return emailMonitors.computeIfAbsent(normalizedEmail, ignored -> new Object());
    }
}
