package com.nhom5.toeicbackend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Typed DTO kết quả khởi tạo phiên luyện tập (POST /api/practice/start).
 */
public record PracticeStartResponse(
        boolean success,
        String mode,
        Integer examId,
        String title,
        boolean timed,
        int durationMinutes,
        List<String> selectedParts,
        Integer topicId,
        Integer levelId,
        Integer limit,
        @JsonInclude(JsonInclude.Include.NON_NULL) String practiceToken,
        int totalQuestions,
        List<LearnerStimulusDto> stimuli,
        List<LearnerQuestionDto> questions
) {}
