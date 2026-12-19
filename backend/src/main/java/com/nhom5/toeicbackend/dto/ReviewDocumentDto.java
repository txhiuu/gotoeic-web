package com.nhom5.toeicbackend.dto;

/**
 * Tài liệu ngữ cảnh đầy đủ phục vụ xem lại bài đã nộp (SUBMITTED) hoặc Quản trị viên.
 */
public record ReviewDocumentDto(
        String docType,
        String title,
        String header,
        String body,
        String content,
        String translationVi
) {}
