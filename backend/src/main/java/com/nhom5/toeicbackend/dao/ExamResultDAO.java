package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.ExamResult;
import com.nhom5.toeicbackend.model.ExamResultDetail;

import java.util.List;
import java.util.Optional;

public interface ExamResultDAO {
    Optional<ExamResult> findById(int id);
    List<ExamResult> findByUserId(int userId);
    List<ExamResult> findByUserIdFiltered(int userId, String examType, String skill);
    Optional<ExamResult> findBySubmissionId(int userId, int examId, String submissionId);
    List<ExamResultDetail> findDetailsByResultId(int resultId);
    int update(ExamResult res);

    int saveAndGetId(ExamResult res);
    void saveExamResultDetail(int resultId, int questionId, String selectedAnswer, boolean isCorrect);
    void saveExamResultDetail(int resultId, int questionId, String selectedAnswer, boolean isCorrect,
                              boolean isFlagged, String responseText, String audioResponseUrl);
    void saveExamResultDetail(ExamResultDetail detail);
}
