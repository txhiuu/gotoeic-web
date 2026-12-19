package com.nhom5.toeicbackend.dto;

import java.util.List;

/**
 * Typed DTO cho Stimulus đầy đủ sau khi nộp bài (SUBMITTED) hoặc cho Quản trị viên.
 */
public record ReviewStimulusDto(
        Integer id,
        String stimulusCode,
        Integer partId,
        String partCode,
        String skill,
        String stimulusType,
        String title,
        String contentText,
        List<ReviewDocumentDto> documents,
        String translationVi,
        String audioUrl,
        String imageUrl,
        String transcriptEn,
        String transcriptVi
) {}
