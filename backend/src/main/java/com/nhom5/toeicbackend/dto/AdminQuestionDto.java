package com.nhom5.toeicbackend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/**
 * Typed DTO dành riêng cho Quản trị viên (Admin), tách biệt hoàn toàn với LearnerQuestionDto.
 * Chỉ sử dụng tại các endpoint được AdminInterceptor hoặc phân quyền ADMIN xác thực.
 */
public record AdminQuestionDto(
        Integer id,
        Integer examId,
        String questionCode,
        String content,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        String part,
        Integer partId,
        String questionType,
        Integer stimulusId,
        Integer stimulusOrder,
        String stimulusTitle,
        String stimulusType,
        Integer taskNumber,
        Integer prepSeconds,
        Integer responseSeconds,
        Integer playLimit,
        boolean hideOptionsDuringTest,
        boolean hideContentDuringTest,
        String passageText,
        List<ReviewDocumentDto> documents,
        String timeNote,
        String keywords,
        String audioUrl,
        String imageUrl,
        Integer topicId,
        Integer levelId,
        String correctAnswer,
        String explanation,
        Map<String, Object> explanationDetail,
        String transcriptEn,
        String transcriptVi,
        String translationVi,
        String stimulusTranslationVi,
        String sampleAnswer,
        String rubric,
        @JsonInclude(JsonInclude.Include.NON_NULL) String skill,
        @JsonInclude(JsonInclude.Include.NON_NULL) String topicName,
        @JsonInclude(JsonInclude.Include.NON_NULL) String levelName,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ownPassageText,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ownAudioUrl,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ownImageUrl,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ownTranscriptEn,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ownTranscriptVi,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<Map<String, Object>> linkedExams,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer linkedExamCount,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean hasExamResults
) {}
