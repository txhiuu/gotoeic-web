package com.nhom5.toeicbackend.dto;

import java.util.List;

/**
 * Typed DTO thông tin đề thi an toàn cho học viên (GET /api/exam/info/{examId}).
 */
public record ExamInfoResponse(
        int examId,
        String title,
        int durationMinutes,
        int totalQuestions,
        List<LearnerQuestionDto> questions
) {}
