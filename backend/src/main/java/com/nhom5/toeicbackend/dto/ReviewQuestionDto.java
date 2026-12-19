package com.nhom5.toeicbackend.dto;

import java.util.List;
import java.util.Map;

/**
 * Typed DTO câu hỏi cho màn hình xem lại bài thi sau khi nộp (exam_results.status = 'SUBMITTED').
 */
public record ReviewQuestionDto(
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
        String rubric
) {}
