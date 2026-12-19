package com.nhom5.toeicbackend.dto;

/**
 * Điểm dữ liệu thống kê theo ngày thực tế có bài nộp (múi giờ Asia/Ho_Chi_Minh).
 */
public record TrendPointDto(
        String date,
        int attemptsCount,
        int mcqQuestions,
        int mcqCorrect,
        Double accuracyPercent,
        Double averageScore10,
        Integer averageToeicLrScore
) {}
