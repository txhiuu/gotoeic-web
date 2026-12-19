package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.ExamDraft;

import java.util.Optional;

public interface ExamDraftDAO {
    ExamDraft upsert(ExamDraft draft);
    Optional<ExamDraft> findByUserExamAndKey(int userId, int examId, String draftKey);
    void deleteByUserExamAndKey(int userId, int examId, String draftKey);
}
