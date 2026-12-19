package com.nhom5.toeicbackend.dto;

import com.nhom5.toeicbackend.model.ExamSection;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

/**
 * Typed DTO chi tiết đề thi công khai kèm danh sách câu hỏi/stimulus an toàn cho học viên (GET /api/exams/{id}).
 */
public record ExamDetailResponse(
        Integer id,
        String examCode,
        String title,
        String description,
        Integer durationMinutes,
        boolean isPublic,
        int questionCount,
        Map<String, Integer> partBreakdown,
        List<ExamSection> sections,
        String skillGroup,
        Timestamp createdAt,
        List<LearnerStimulusDto> stimuli,
        int filteredQuestionCount,
        List<LearnerQuestionDto> questions
) {}
