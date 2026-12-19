package com.nhom5.toeicbackend.dto;

import com.nhom5.toeicbackend.model.ExamSection;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

/**
 * Typed DTO tóm tắt đề thi công khai trả về tại GET /api/exams.
 */
public record ExamSummaryDto(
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
        Timestamp createdAt
) {}
