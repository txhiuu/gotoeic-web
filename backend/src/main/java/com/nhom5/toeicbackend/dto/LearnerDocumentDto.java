package com.nhom5.toeicbackend.dto;

/**
 * Tài liệu ngữ cảnh an toàn hiển thị cho học viên trước khi nộp bài.
 * Tuyệt đối không chứa translationVi, transcript hay thông tin đáp án.
 */
public record LearnerDocumentDto(
        String docType,
        String title,
        String header,
        String body,
        String content
) {}
