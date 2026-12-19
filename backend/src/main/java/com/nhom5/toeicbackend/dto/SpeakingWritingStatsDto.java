package com.nhom5.toeicbackend.dto;

/**
 * Thống kê hoạt động Speaking / Writing đã nộp (tuyệt đối không quy đổi điểm MCQ hay gán điểm AI giả).
 */
public record SpeakingWritingStatsDto(
        int speakingAttemptsCount,
        int writingAttemptsCount,
        int speakingTasksTotal,
        int speakingTasksCompleted,
        int writingTasksTotal,
        int writingTasksCompleted,
        String evaluationMode,
        String note
) {}
