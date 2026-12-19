package com.nhom5.toeicbackend.dto;

import java.util.List;

/**
 * Typed DTO cho Stimulus gửi về học viên trước khi nộp bài.
 * Chỉ chứa thông tin đề bài và media hiển thị; hoàn toàn không có transcript hay translationVi.
 */
public record LearnerStimulusDto(
        Integer id,
        String stimulusCode,
        Integer partId,
        String partCode,
        String skill,
        String stimulusType,
        String title,
        String contentText,
        List<LearnerDocumentDto> documents,
        String audioUrl,
        String imageUrl
) {}
