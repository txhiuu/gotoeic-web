package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.SpeakingSubmission;

import java.util.List;
import java.util.Optional;

public interface SpeakingSubmissionDAO {
    SpeakingSubmission upsert(SpeakingSubmission submission);
    Optional<SpeakingSubmission> findByStorageFileName(String storageFileName);
    List<SpeakingSubmission> findByUserExamAndAttempt(int userId, int examId, String attemptKey);
    List<SpeakingSubmission> findByExamResultId(int examResultId);
    void attachExamResultId(int userId, int examId, String attemptKey, int questionId, int examResultId);
}
