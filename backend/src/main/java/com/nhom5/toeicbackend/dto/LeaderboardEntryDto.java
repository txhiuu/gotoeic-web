package com.nhom5.toeicbackend.dto;

import java.sql.Timestamp;

/**
 * Một dòng trên bảng xếp hạng học viên (chỉ chứa thông tin công khai tối thiểu, không email/phone/password/userId).
 */
public record LeaderboardEntryDto(
        int rank,
        String displayName,
        int toeicScore,
        int listeningToeicScore,
        int readingToeicScore,
        int totalCorrect,
        int totalQuestions,
        double accuracyPercent,
        String examTitle,
        Timestamp achievedAt,
        boolean currentUser
) {}
