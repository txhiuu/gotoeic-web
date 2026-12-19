package com.nhom5.toeicbackend.dto;

import java.sql.Timestamp;

/**
 * Tóm tắt lượt thi gần đây trong GET /api/stats/me (không chứa đáp án hoặc dữ liệu nhạy cảm).
 */
public record StudentRecentAttemptDto(
        int id,
        int examId,
        String examTitle,
        String examType,
        String sectionMode,
        String skill,
        double score,
        int totalCorrect,
        int totalQuestions,
        Integer listeningToeicScore,
        Integer readingToeicScore,
        Integer durationSeconds,
        Timestamp submittedAt
) {}
