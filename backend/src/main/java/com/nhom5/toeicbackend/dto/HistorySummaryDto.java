package com.nhom5.toeicbackend.dto;

import java.sql.Timestamp;

/**
 * Typed DTO tóm tắt một lượt làm bài trong danh sách lịch sử (GET /api/history).
 */
public record HistorySummaryDto(
        int id,
        int userId,
        int examId,
        String examTitle,
        double score,
        int totalCorrect,
        int totalQuestions,
        Timestamp submittedAt,
        String examType,
        String sectionMode,
        String skill,
        String selectedParts,
        Integer durationSeconds,
        Integer listeningToeicScore,
        Integer readingToeicScore,
        String status
) {}
