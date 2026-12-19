package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dto.ExamInfoResponse;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tầng nghiệp vụ (Service Interface) cho Use Case Nộp bài & Chấm điểm 4 kỹ năng TOEIC
 * Giữ tương thích ngược với Sequence Diagram 2 và toàn bộ test cũ.
 */
public interface NopBaiService {

    record PracticeCriteria(
            Integer topicId,
            Integer levelId,
            Integer limit,
            List<Integer> issuedQuestionIds,
            List<String> issuedParts,
            String issuedSkill
    ) {}

    Map<String, Object> layThongTinNopBai(int maBaiLam);

    default ExamInfoResponse layThongTinNopBaiDto(int maBaiLam) {
        return null;
    }

    Map<String, Object> nopBai(int maBaiLam, int userId, Map<String, String> dsDapAnDaChon);

    default Map<String, Object> nopBai(int maBaiLam, int userId, Map<String, String> dsDapAnDaChon, String submissionId) {
        return nopBai(maBaiLam, userId, dsDapAnDaChon);
    }

    default Map<String, Object> nopBaiFull(
            int maBaiLam,
            int userId,
            Map<String, String> dsDapAnDaChon,
            String submissionId,
            String sectionMode,
            String skill,
            List<String> selectedParts,
            List<Integer> explicitQuestionIds,
            Integer durationSeconds,
            Set<Integer> flaggedIds,
            Map<String, String> writingResponses,
            Map<String, Object> speakingResponses,
            String attemptKey,
            String draftKey) {
        return nopBai(maBaiLam, userId, dsDapAnDaChon, submissionId);
    }

    default Map<String, Object> nopBaiFull(
            int maBaiLam,
            int userId,
            Map<String, String> dsDapAnDaChon,
            String submissionId,
            String sectionMode,
            String skill,
            List<String> selectedParts,
            List<Integer> explicitQuestionIds,
            Integer durationSeconds,
            Set<Integer> flaggedIds,
            Map<String, String> writingResponses,
            Map<String, Object> speakingResponses,
            String attemptKey,
            String draftKey,
            PracticeCriteria practiceCriteria) {
        return nopBaiFull(
                maBaiLam, userId, dsDapAnDaChon, submissionId,
                sectionMode, skill, selectedParts, explicitQuestionIds,
                durationSeconds, flaggedIds, writingResponses, speakingResponses,
                attemptKey, draftKey
        );
    }

    default Map<String, Object> findExistingSubmissionResult(int maBaiLam, int userId, String submissionId) {
        return null;
    }
}
