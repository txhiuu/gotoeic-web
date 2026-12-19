package com.nhom5.toeicbackend.dto;

/**
 * Thống kê theo từng kỹ năng trắc nghiệm (LISTENING hoặc READING).
 */
public record SkillStatsDto(
        String skill,
        int attemptsCount,
        int answeredQuestions,
        int correctQuestions,
        Double accuracyPercent,
        Double averageToeicScore,
        Integer bestToeicScore
) {}
