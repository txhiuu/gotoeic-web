package com.nhom5.toeicbackend.dto;

import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.model.Stimulus;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Chuẩn hóa response câu hỏi và stimulus bằng Typed DTO tách biệt 3 góc nhìn:
 * 1) Người học trước khi nộp bài (`toLearnerDto` / `toLearnerStimulusDto`):
 *    - Dùng `LearnerQuestionDto` / `LearnerStimulusDto` / `LearnerDocumentDto`: hoàn toàn không khai báo
 *      `correctAnswer`, `explanation`, `explanationDetail`, `transcript*`, `translationVi`, `sampleAnswer`, `rubric`.
 *    - Tự động ẩn nội dung text cho các câu nghe thuần túy Part 1 & Part 2 (`hideOptionsDuringTest`, `hideContentDuringTest`)
 *      và không trả `optionA..D` (tránh lộ `Sample:` legacy) trên nhiệm vụ Speaking/Writing.
 * 2) Người học sau khi nộp bài / xem lại lịch sử (`toReviewDto` / `toReviewStimulusDto`).
 * 3) Quản trị viên (`toAdminDto` / `toAdminDetailDto`).
 */
public final class QuestionDtoMapper {

    private QuestionDtoMapper() {
    }

    public static LearnerQuestionDto toLearnerDto(Question q) {
        boolean hideContent = Boolean.TRUE.equals(q.getHideContentDuringTest());
        boolean hideOptions = Boolean.TRUE.equals(q.getHideOptionsDuringTest());
        boolean isOpenEnded = isOpenEndedQuestion(q);

        String safeContent = hideContent ? "Listen to the audio and choose the best response." : q.getContent();
        String safePassage = hideContent ? null : q.getPassageText();

        String optionA;
        String optionB;
        String optionC;
        String optionD;
        if (isOpenEnded) {
            optionA = null;
            optionB = null;
            optionC = null;
            optionD = null;
        } else if (hideOptions) {
            optionA = q.getOptionA() != null ? "Option A" : null;
            optionB = q.getOptionB() != null ? "Option B" : null;
            optionC = q.getOptionC() != null ? "Option C" : null;
            optionD = q.getOptionD() != null ? "Option D" : null;
        } else {
            optionA = q.getOptionA();
            optionB = q.getOptionB();
            optionC = q.getOptionC();
            optionD = q.getOptionD();
        }

        String safeTimeNote = firstNonBlank(q.getTimeNote(), stripPrefix(q.getOptionB(), "Time:"));
        String safeKeywords = firstNonBlank(q.getKeywords(), stripPrefix(q.getOptionC(), "Requirements:"));

        return new LearnerQuestionDto(
                q.getId(),
                q.getExamId(),
                q.getQuestionCode(),
                safeContent,
                optionA,
                optionB,
                optionC,
                optionD,
                q.getPart(),
                q.getPartId(),
                q.getQuestionType(),
                q.getStimulusId(),
                q.getStimulusOrder(),
                q.getStimulusTitle(),
                q.getStimulusType(),
                q.getTaskNumber(),
                q.getPrepSeconds(),
                q.getResponseSeconds(),
                q.getPlayLimit(),
                hideOptions,
                hideContent,
                safePassage,
                toLearnerDocuments(q.getDocumentsJson()),
                safeTimeNote,
                safeKeywords,
                q.getAudioUrl(),
                q.getImageUrl(),
                q.getTopicId(),
                q.getLevelId()
        );
    }

    public static ReviewQuestionDto toReviewDto(Question q) {
        return new ReviewQuestionDto(
                q.getId(),
                q.getExamId(),
                q.getQuestionCode(),
                q.getContent(),
                q.getOptionA(),
                q.getOptionB(),
                q.getOptionC(),
                q.getOptionD(),
                q.getPart(),
                q.getPartId(),
                q.getQuestionType(),
                q.getStimulusId(),
                q.getStimulusOrder(),
                q.getStimulusTitle(),
                q.getStimulusType(),
                q.getTaskNumber(),
                q.getPrepSeconds(),
                q.getResponseSeconds(),
                q.getPlayLimit(),
                Boolean.TRUE.equals(q.getHideOptionsDuringTest()),
                Boolean.TRUE.equals(q.getHideContentDuringTest()),
                q.getPassageText(),
                toReviewDocuments(q.getDocumentsJson()),
                q.getTimeNote(),
                q.getKeywords(),
                q.getAudioUrl(),
                q.getImageUrl(),
                q.getTopicId(),
                q.getLevelId(),
                q.getCorrectAnswer(),
                q.getExplanation(),
                JsonUtil.parseObjectOrNull(q.getExplanationDetail()),
                q.getTranscriptEn(),
                q.getTranscriptVi(),
                q.getTranslationVi(),
                q.getStimulusTranslationVi(),
                q.getSampleAnswer(),
                q.getRubric()
        );
    }

    public static AdminQuestionDto toAdminDto(Question q) {
        return new AdminQuestionDto(
                q.getId(),
                q.getExamId(),
                q.getQuestionCode(),
                q.getContent(),
                q.getOptionA(),
                q.getOptionB(),
                q.getOptionC(),
                q.getOptionD(),
                q.getPart(),
                q.getPartId(),
                q.getQuestionType(),
                q.getStimulusId(),
                q.getStimulusOrder(),
                q.getStimulusTitle(),
                q.getStimulusType(),
                q.getTaskNumber(),
                q.getPrepSeconds(),
                q.getResponseSeconds(),
                q.getPlayLimit(),
                Boolean.TRUE.equals(q.getHideOptionsDuringTest()),
                Boolean.TRUE.equals(q.getHideContentDuringTest()),
                q.getPassageText(),
                toReviewDocuments(q.getDocumentsJson()),
                q.getTimeNote(),
                q.getKeywords(),
                q.getAudioUrl(),
                q.getImageUrl(),
                q.getTopicId(),
                q.getLevelId(),
                q.getCorrectAnswer(),
                q.getExplanation(),
                JsonUtil.parseObjectOrNull(q.getExplanationDetail()),
                q.getTranscriptEn(),
                q.getTranscriptVi(),
                q.getTranslationVi(),
                q.getStimulusTranslationVi(),
                q.getSampleAnswer(),
                q.getRubric(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    public static AdminQuestionDto toAdminDetailDto(
            Question q,
            Question raw,
            List<Map<String, Object>> linkedExams,
            boolean hasExamResults,
            String skill,
            String topicName,
            String levelName) {
        return new AdminQuestionDto(
                q.getId(),
                q.getExamId(),
                q.getQuestionCode(),
                q.getContent(),
                q.getOptionA(),
                q.getOptionB(),
                q.getOptionC(),
                q.getOptionD(),
                q.getPart(),
                q.getPartId(),
                q.getQuestionType(),
                q.getStimulusId(),
                q.getStimulusOrder(),
                q.getStimulusTitle(),
                q.getStimulusType(),
                q.getTaskNumber(),
                q.getPrepSeconds(),
                q.getResponseSeconds(),
                q.getPlayLimit(),
                Boolean.TRUE.equals(q.getHideOptionsDuringTest()),
                Boolean.TRUE.equals(q.getHideContentDuringTest()),
                q.getPassageText(),
                toReviewDocuments(q.getDocumentsJson()),
                q.getTimeNote(),
                q.getKeywords(),
                q.getAudioUrl(),
                q.getImageUrl(),
                q.getTopicId(),
                q.getLevelId(),
                q.getCorrectAnswer(),
                q.getExplanation(),
                JsonUtil.parseObjectOrNull(q.getExplanationDetail()),
                q.getTranscriptEn(),
                q.getTranscriptVi(),
                q.getTranslationVi(),
                q.getStimulusTranslationVi(),
                q.getSampleAnswer(),
                q.getRubric(),
                skill,
                topicName,
                levelName,
                raw != null ? raw.getPassageText() : null,
                raw != null ? raw.getAudioUrl() : null,
                raw != null ? raw.getImageUrl() : null,
                raw != null ? raw.getTranscriptEn() : null,
                raw != null ? raw.getTranscriptVi() : null,
                linkedExams != null ? linkedExams : List.of(),
                linkedExams != null ? linkedExams.size() : 0,
                hasExamResults
        );
    }

    public static LearnerStimulusDto toLearnerStimulusDto(Stimulus s) {
        return new LearnerStimulusDto(
                s.getId(),
                s.getStimulusCode(),
                s.getPartId(),
                s.getPartCode(),
                s.getSkill(),
                s.getStimulusType(),
                s.getTitle(),
                s.getContentText(),
                toLearnerDocuments(s.getDocumentsJson()),
                s.getAudioUrl(),
                s.getImageUrl()
        );
    }

    public static ReviewStimulusDto toReviewStimulusDto(Stimulus s) {
        return new ReviewStimulusDto(
                s.getId(),
                s.getStimulusCode(),
                s.getPartId(),
                s.getPartCode(),
                s.getSkill(),
                s.getStimulusType(),
                s.getTitle(),
                s.getContentText(),
                toReviewDocuments(s.getDocumentsJson()),
                s.getTranslationVi(),
                s.getAudioUrl(),
                s.getImageUrl(),
                s.getTranscriptEn(),
                s.getTranscriptVi()
        );
    }

    private static List<LearnerDocumentDto> toLearnerDocuments(String documentsJson) {
        List<Map<String, Object>> parsed = JsonUtil.parseListOfObjectsOrEmpty(documentsJson);
        if (parsed.isEmpty()) {
            return List.of();
        }
        return parsed.stream()
                .map(doc -> new LearnerDocumentDto(
                        asString(doc.get("docType")),
                        asString(doc.get("title")),
                        asString(doc.get("header")),
                        asString(doc.get("body")),
                        asString(doc.get("content"))
                ))
                .toList();
    }

    private static List<ReviewDocumentDto> toReviewDocuments(String documentsJson) {
        List<Map<String, Object>> parsed = JsonUtil.parseListOfObjectsOrEmpty(documentsJson);
        if (parsed.isEmpty()) {
            return List.of();
        }
        return parsed.stream()
                .map(doc -> new ReviewDocumentDto(
                        asString(doc.get("docType")),
                        asString(doc.get("title")),
                        asString(doc.get("header")),
                        asString(doc.get("body")),
                        asString(doc.get("content")),
                        asString(doc.get("translationVi"))
                ))
                .toList();
    }

    private static boolean isOpenEndedQuestion(Question q) {
        if (q.getQuestionType() != null) {
            String upper = q.getQuestionType().trim().toUpperCase(Locale.ROOT);
            if ("SPEAKING".equals(upper) || "WRITING".equals(upper)) {
                return true;
            }
        }
        if (q.getPart() != null) {
            String lower = q.getPart().trim().toLowerCase(Locale.ROOT);
            return lower.contains("speaking") || lower.contains("writing");
        }
        return false;
    }

    private static String stripPrefix(String raw, String prefix) {
        if (raw != null && raw.startsWith(prefix)) {
            String trimmed = raw.substring(prefix.length()).trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        return null;
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary;
        }
        return fallback;
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
