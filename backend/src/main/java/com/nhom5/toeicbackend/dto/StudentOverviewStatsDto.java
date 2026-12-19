package com.nhom5.toeicbackend.dto;

import java.sql.Timestamp;

/**
 * Chỉ số tổng quan tiến độ học tập cá nhân của học viên hiện tại (từ DB thực tế, chỉ tính status = SUBMITTED).
 */
public record StudentOverviewStatsDto(
        int totalSubmittedAttempts,
        int mcqAttemptsCount,
        int totalMcqQuestions,
        int totalMcqCorrect,
        Double mcqAccuracyPercent,
        Double averageMcqScore10,
        Integer bestToeicLrScore,
        Integer latestToeicLrScore,
        int fullTestAttemptsCount,
        int practiceAttemptsCount,
        int listeningAttemptsCount,
        int readingAttemptsCount,
        int speakingAttemptsCount,
        int writingAttemptsCount,
        Timestamp lastAttemptAt
) {}
