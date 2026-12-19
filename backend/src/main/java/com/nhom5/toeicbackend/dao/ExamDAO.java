package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Exam;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ExamDAO {
    Optional<Exam> findById(int id);

    Optional<Exam> findByExamCode(String examCode);

    List<Exam> findAll();

    List<Exam> findAllPublic();

    List<Exam> findExamsByUserId(int userId);

    List<Map<String, Object>> findAdminExamsPaged(String search, Boolean isPublic, String skill, int limit, int offset);

    long countAdminExams(String search, Boolean isPublic, String skill);

    int save(Exam exam);

    Exam saveAndReturn(Exam exam);

    int update(Exam exam);

    int updateVisibility(int examId, boolean isPublic);

    int delete(int id);

    int deleteWithCleanup(int id);

    boolean hasExamResults(int examId);

    boolean hasDependentSubmissions(int examId);
}
