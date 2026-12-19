package com.nhom5.toeicbackend.dto;

/**
 * Thống kê kết quả MCQ theo từng Part TOEIC (Part 1 - Part 7).
 */
public record PartStatsDto(
        Integer partId,
        String partCode,
        String partName,
        String skill,
        int answeredQuestions,
        int correctQuestions,
        Double accuracyPercent
) {}
