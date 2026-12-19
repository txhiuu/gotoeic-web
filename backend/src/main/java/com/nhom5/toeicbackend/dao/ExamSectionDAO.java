package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.ExamSection;

import java.util.List;
import java.util.Map;

public interface ExamSectionDAO {
    List<ExamSection> findByExamId(int examId);

    void replaceSections(int examId, List<ExamSection> sections);

    Map<String, Integer> countAssignedQuestionsBySkill(int examId);

    void syncSectionQuestionCounts(int examId);
}
