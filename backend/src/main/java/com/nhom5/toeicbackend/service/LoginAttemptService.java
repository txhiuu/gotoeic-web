package com.nhom5.toeicbackend.service;

public interface LoginAttemptService {

    record AttemptStatus(boolean locked, int failedAttempts, int remainingAttempts, long lockedSeconds) {
    }

    AttemptStatus checkLockStatus(String normalizedEmail);

    AttemptStatus recordFailedAttempt(String normalizedEmail);

    void recordSuccessfulLogin(String normalizedEmail);
}
