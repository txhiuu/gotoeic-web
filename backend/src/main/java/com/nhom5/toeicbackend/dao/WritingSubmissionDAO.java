package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.WritingSubmission;

import java.util.List;

public interface WritingSubmissionDAO {
    WritingSubmission upsert(WritingSubmission submission);
    List<WritingSubmission> findByUserExamAndAttempt(int userId, int examId, String attemptKey);
    List<WritingSubmission> findByExamResultId(int examResultId);
    void markSubmittedForResult(int userId, int examId, String attemptKey, int questionId, int examResultId, String responseText, int wordCount);
}
