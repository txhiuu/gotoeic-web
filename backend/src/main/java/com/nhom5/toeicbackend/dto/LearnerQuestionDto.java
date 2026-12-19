package com.nhom5.toeicbackend.dto;

import java.util.List;

/**
 * Typed DTO câu hỏi cho học viên trước khi nộp bài.
 * Không khai báo correctAnswer, explanation, explanationDetail, transcriptEn,
 * transcriptVi, translationVi, stimulusTranslationVi, sampleAnswer hay rubric
 * để các trường này không bao giờ tồn tại (kể cả giá trị null) trong JSON trả về.
 */
public record LearnerQuestionDto(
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
        List<LearnerDocumentDto> documents,
        String timeNote,
        String keywords,
        String audioUrl,
        String imageUrl,
        Integer topicId,
        Integer levelId
) {}
