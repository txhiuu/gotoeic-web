package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dao.*;
import com.nhom5.toeicbackend.dto.ExamInfoResponse;
import com.nhom5.toeicbackend.dto.LearnerQuestionDto;
import com.nhom5.toeicbackend.dto.QuestionDtoMapper;
import com.nhom5.toeicbackend.dto.ReviewQuestionDto;
import com.nhom5.toeicbackend.dto.ReviewStimulusDto;
import com.nhom5.toeicbackend.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class NopBaiServiceImpl implements NopBaiService {

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired
    private ExamResultDAO examResultDAO;

    @Autowired(required = false)
    private StimulusDAO stimulusDAO;

    @Autowired(required = false)
    private SpeakingSubmissionDAO speakingSubmissionDAO;

    @Autowired(required = false)
    private WritingSubmissionDAO writingSubmissionDAO;

    @Autowired(required = false)
    private ExamDraftDAO examDraftDAO;

    @Autowired(required = false)
    private ExamSectionDAO examSectionDAO;

    @Autowired(required = false)
    private TopicDAO topicDAO;

    @Autowired(required = false)
    private LevelDAO levelDAO;

    public NopBaiServiceImpl() {
    }

    public NopBaiServiceImpl(ExamDAO examDAO, QuestionDAO questionDAO, ExamResultDAO examResultDAO) {
        this.examDAO = examDAO;
        this.questionDAO = questionDAO;
        this.examResultDAO = examResultDAO;
    }

    @Override
    public Map<String, Object> layThongTinNopBai(int maBaiLam) {
        ExamInfoResponse info = layThongTinNopBaiDto(maBaiLam);

        Map<String, Object> data = new HashMap<>();
        data.put("examId", info.examId());
        data.put("title", info.title());
        data.put("durationMinutes", info.durationMinutes());
        data.put("totalQuestions", info.totalQuestions());
        data.put("questions", info.questions());

        return data;
    }

    @Override
    public ExamInfoResponse layThongTinNopBaiDto(int maBaiLam) {
        Optional<Exam> examOpt = examDAO.findById(maBaiLam);
        List<Question> questions = questionDAO.getCAUHOI(maBaiLam);

        List<LearnerQuestionDto> safeQuestions = questions.stream()
                .map(QuestionDtoMapper::toLearnerDto)
                .toList();

        return new ExamInfoResponse(
                maBaiLam,
                examOpt.map(Exam::getTitle).orElse("Đề thi thử TOEIC Full Test 01"),
                examOpt.map(Exam::getDurationMinutes).orElse(120),
                safeQuestions.size(),
                safeQuestions
        );
    }

    @Override
    @Transactional
    public Map<String, Object> nopBai(int maBaiLam, int userId, Map<String, String> dsDapAnDaChon) {
        return nopBai(maBaiLam, userId, dsDapAnDaChon, null);
    }

    @Override
    @Transactional
    public Map<String, Object> nopBai(int maBaiLam, int userId, Map<String, String> dsDapAnDaChon, String submissionId) {
        return nopBaiFull(
                maBaiLam, userId, dsDapAnDaChon, submissionId,
                "FULL_TEST", null, List.of(), List.of(), null,
                Set.of(), Collections.emptyMap(), Collections.emptyMap(),
                null, null
        );
    }

    @Override
    @Transactional
    public Map<String, Object> nopBaiFull(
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
        return nopBaiFull(
                maBaiLam, userId, dsDapAnDaChon, submissionId,
                sectionMode, skill, selectedParts, explicitQuestionIds,
                durationSeconds, flaggedIds, writingResponses, speakingResponses,
                attemptKey, draftKey, null
        );
    }

    @Override
    @Transactional
    public Map<String, Object> nopBaiFull(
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

        String normalizedSubmissionId = (submissionId == null || submissionId.isBlank()) ? null : submissionId.trim();
        if (normalizedSubmissionId != null) {
            Optional<ExamResult> existingOpt = examResultDAO.findBySubmissionId(userId, maBaiLam, normalizedSubmissionId);
            if (existingOpt.isPresent()) {
                return buildResponseFromExistingResult(existingOpt.get());
            }
        }

        if (dsDapAnDaChon == null) dsDapAnDaChon = Collections.emptyMap();
        if (flaggedIds == null) flaggedIds = Collections.emptySet();
        if (writingResponses == null) writingResponses = Collections.emptyMap();
        if (speakingResponses == null) speakingResponses = Collections.emptyMap();

        String normalizedMode;
        if (sectionMode == null || sectionMode.isBlank() || "FULL_TEST".equalsIgnoreCase(sectionMode.trim())) {
            normalizedMode = "FULL_TEST";
        } else if ("PRACTICE".equalsIgnoreCase(sectionMode.trim())) {
            normalizedMode = "PRACTICE";
        } else {
            throw new IllegalArgumentException("Chế độ làm bài (sectionMode) không hợp lệ.");
        }

        List<Question> allExamQuestions = deduplicateQuestions(questionDAO.getCAUHOI(maBaiLam));
        if (allExamQuestions.isEmpty()) {
            throw new IllegalArgumentException("Đề thi chưa có câu hỏi để chấm điểm.");
        }

        List<Question> scopedQuestions = resolveScopedQuestions(
                maBaiLam, allExamQuestions, normalizedMode, skill, selectedParts, explicitQuestionIds, practiceCriteria
        );
        if (scopedQuestions.isEmpty()) {
            throw new IllegalArgumentException("Không có câu hỏi phù hợp trong phần thi hoặc chế độ đã chọn.");
        }

        validateSubmissionResponsesAgainstScope(scopedQuestions, dsDapAnDaChon, writingResponses, speakingResponses);

        String resolvedSkill = resolveSubmissionSkill(skill, scopedQuestions);
        String resolvedAttemptKey = (attemptKey == null || attemptKey.isBlank()) ? "default_exam_" + maBaiLam : attemptKey.trim();

        Map<Integer, SpeakingSubmission> savedSpeakingMap = new HashMap<>();
        if (speakingSubmissionDAO != null) {
            for (SpeakingSubmission s : speakingSubmissionDAO.findByUserExamAndAttempt(userId, maBaiLam, resolvedAttemptKey)) {
                savedSpeakingMap.put(s.getQuestionId(), s);
            }
        }

        int mcqTotal = 0;
        int mcqCorrect = 0;
        int listeningTotal = 0;
        int listeningCorrect = 0;
        int readingTotal = 0;
        int readingCorrect = 0;
        int openEndedTotal = 0;
        int openEndedSubmitted = 0;

        Map<String, String> correctAnswers = new LinkedHashMap<>();
        Map<String, String> explanations = new LinkedHashMap<>();
        List<Map<String, Object>> details = new ArrayList<>();
        List<ExamResultDetail> detailRows = new ArrayList<>();
        Map<String, int[]> partStats = new LinkedHashMap<>(); // [correct, total, openEnded]

        for (Question q : scopedQuestions) {
            String qKey = String.valueOf(q.getId());
            String qType = q.getQuestionType() == null ? "MCQ" : q.getQuestionType().trim().toUpperCase(Locale.ROOT);
            String partLabel = q.getPart() != null ? q.getPart() : "Other";
            boolean isFlagged = flaggedIds.contains(q.getId());
            boolean isOpenEnded = "SPEAKING".equals(qType) || "WRITING".equals(qType);

            int[] pCounters = partStats.computeIfAbsent(partLabel, k -> new int[]{0, 0, 0});
            pCounters[1]++;

            String explanation = q.getExplanation() == null ? "" : q.getExplanation();
            explanations.put(qKey, explanation);

            ExamResultDetail dbDetail = new ExamResultDetail();
            dbDetail.setQuestionId(q.getId());
            dbDetail.setFlagged(isFlagged);
            dbDetail.setQuestionType(qType);

            Map<String, Object> detailItem = new LinkedHashMap<>();
            detailItem.put("questionId", q.getId());
            detailItem.put("part", partLabel);
            detailItem.put("questionType", qType);
            detailItem.put("isFlagged", isFlagged);
            detailItem.put("explanation", explanation);

            if (!isOpenEnded) {
                mcqTotal++;
                String correctAns = q.getCorrectAnswer() == null ? "" : q.getCorrectAnswer().trim().toUpperCase(Locale.ROOT);
                String selected = dsDapAnDaChon.get(qKey);
                String normalizedSelected = (selected == null || selected.isBlank()) ? "" : selected.trim().toUpperCase(Locale.ROOT);

                boolean isCorrect = !correctAns.isEmpty()
                        && !"-".equals(normalizedSelected)
                        && normalizedSelected.equalsIgnoreCase(correctAns);
                if (isCorrect) {
                    mcqCorrect++;
                    pCounters[0]++;
                }

                if (isListeningPart(partLabel)) {
                    listeningTotal++;
                    if (isCorrect) listeningCorrect++;
                } else {
                    readingTotal++;
                    if (isCorrect) readingCorrect++;
                }

                correctAnswers.put(qKey, correctAns);
                dbDetail.setSelectedAnswer(normalizedSelected);
                dbDetail.setCorrect(isCorrect);
                dbDetail.setGradingStatus("GRADED");

                detailItem.put("selectedOption", normalizedSelected);
                detailItem.put("correctAnswer", correctAns);
                detailItem.put("isCorrect", isCorrect);
                detailItem.put("gradingStatus", "GRADED");
            } else {
                openEndedTotal++;
                pCounters[2]++;
                correctAnswers.put(qKey, "");
                dbDetail.setSelectedAnswer("");
                dbDetail.setCorrect(null); // Tuyệt đối không chấm điểm giả cho Speaking/Writing

                if ("WRITING".equals(qType)) {
                    String essay = writingResponses.getOrDefault(qKey, "");
                    String cleanEssay = essay == null ? "" : essay.trim();
                    int wc = cleanEssay.isEmpty() ? 0 : cleanEssay.split("\\s+").length;
                    String gStatus = cleanEssay.isEmpty() ? "UNANSWERED" : "PENDING_REVIEW";
                    if (!cleanEssay.isEmpty()) {
                        openEndedSubmitted++;
                    }
                    dbDetail.setResponseText(cleanEssay.isEmpty() ? null : cleanEssay);
                    dbDetail.setWordCount(wc);
                    dbDetail.setGradingStatus(gStatus);

                    detailItem.put("selectedOption", "");
                    detailItem.put("correctAnswer", null);
                    detailItem.put("isCorrect", null);
                    detailItem.put("responseText", cleanEssay);
                    detailItem.put("wordCount", wc);
                    detailItem.put("gradingStatus", gStatus);
                } else {
                    // SPEAKING
                    Object spkObj = speakingResponses.get(qKey);
                    String audioUrl = null;
                    Integer recDuration = null;
                    if (spkObj instanceof String str && !str.isBlank()) {
                        audioUrl = str.trim();
                    } else if (spkObj instanceof Map<?, ?> spkMap) {
                        if (spkMap.get("audioUrl") != null) {
                            audioUrl = String.valueOf(spkMap.get("audioUrl")).trim();
                        }
                        if (spkMap.get("durationSeconds") instanceof Number n) {
                            recDuration = n.intValue();
                        }
                    }
                    SpeakingSubmission storedSpk = savedSpeakingMap.get(q.getId());
                    if ((audioUrl == null || audioUrl.isBlank()) && storedSpk != null) {
                        audioUrl = storedSpk.getAudioUrl();
                        recDuration = storedSpk.getDurationSeconds();
                    }
                    String gStatus = (audioUrl != null && !audioUrl.isBlank()) ? "PENDING_REVIEW" : "UNANSWERED";
                    if (audioUrl != null && !audioUrl.isBlank()) {
                        openEndedSubmitted++;
                    }
                    dbDetail.setAudioResponseUrl(audioUrl);
                    dbDetail.setRecordingDurationSeconds(recDuration);
                    dbDetail.setGradingStatus(gStatus);

                    detailItem.put("selectedOption", "");
                    detailItem.put("correctAnswer", null);
                    detailItem.put("isCorrect", null);
                    detailItem.put("audioResponseUrl", audioUrl);
                    detailItem.put("recordingDurationSeconds", recDuration);
                    detailItem.put("gradingStatus", gStatus);
                }
            }

            details.add(detailItem);
            detailRows.add(dbDetail);
        }

        double score = mcqTotal > 0
                ? Math.round(((double) mcqCorrect / mcqTotal * 10) * 10.0) / 10.0
                : 0.0;
        int listeningToeic = scale495(listeningCorrect, listeningTotal);
        int readingToeic = scale495(readingCorrect, readingTotal);
        int scoreToeic = mcqTotal > 0 ? computeToeicScore(mcqCorrect, mcqTotal) : 0;

        ExamResult result = new ExamResult();
        result.setUserId(userId);
        result.setExamId(maBaiLam);
        result.setScore(score);
        result.setTotalCorrect(mcqCorrect);
        result.setTotalQuestions(mcqTotal > 0 ? mcqTotal : scopedQuestions.size());
        result.setExamType("PRACTICE".equals(normalizedMode) ? "PRACTICE" : "MOCK");
        result.setStatus("SUBMITTED");
        result.setDurationSeconds(durationSeconds);
        result.setSkill(resolvedSkill);
        result.setSectionMode(normalizedMode);
        if (selectedParts != null && !selectedParts.isEmpty()) {
            result.setSelectedParts(String.join(",", selectedParts));
        }
        result.setCorrectListening(listeningTotal > 0 ? listeningCorrect : null);
        result.setTotalListening(listeningTotal > 0 ? listeningTotal : null);
        result.setCorrectReading(readingTotal > 0 ? readingCorrect : null);
        result.setTotalReading(readingTotal > 0 ? readingTotal : null);
        result.setListeningToeicScore(listeningTotal > 0 ? listeningToeic : null);
        result.setReadingToeicScore(readingTotal > 0 ? readingToeic : null);
        result.setSubmissionId(normalizedSubmissionId);

        int resultId = examResultDAO.saveAndGetId(result);
        if (resultId <= 0) {
            throw new IllegalStateException("Không thể lưu kết quả bài thi.");
        }

        for (ExamResultDetail d : detailRows) {
            d.setResultId(resultId);
            examResultDAO.saveExamResultDetail(d);
            if ("WRITING".equals(d.getQuestionType()) && writingSubmissionDAO != null && d.getResponseText() != null) {
                writingSubmissionDAO.markSubmittedForResult(
                        userId, maBaiLam, resolvedAttemptKey, d.getQuestionId(), resultId,
                        d.getResponseText(), d.getWordCount() != null ? d.getWordCount() : 0
                );
            } else if ("SPEAKING".equals(d.getQuestionType()) && speakingSubmissionDAO != null) {
                speakingSubmissionDAO.attachExamResultId(userId, maBaiLam, resolvedAttemptKey, d.getQuestionId(), resultId);
            }
        }

        if (examDraftDAO != null && draftKey != null && !draftKey.isBlank()) {
            examDraftDAO.deleteByUserExamAndKey(userId, maBaiLam, draftKey.trim());
        }

        return buildRichSubmitResponse(
                resultId, maBaiLam, score, scoreToeic, mcqCorrect,
                mcqTotal > 0 ? mcqTotal : scopedQuestions.size(),
                correctAnswers, explanations, details,
                scopedQuestions, partStats, normalizedMode, resolvedSkill,
                listeningCorrect, listeningTotal, listeningToeic,
                readingCorrect, readingTotal, readingToeic,
                openEndedTotal, openEndedSubmitted, false
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> findExistingSubmissionResult(int maBaiLam, int userId, String submissionId) {
        if (submissionId == null || submissionId.isBlank()) {
            return null;
        }
        return examResultDAO.findBySubmissionId(userId, maBaiLam, submissionId.trim())
                .map(this::buildResponseFromExistingResult)
                .orElse(null);
    }

    public Map<String, Object> buildResponseFromExistingResult(ExamResult existing) {
        if (existing == null || existing.getStatus() == null
                || !"SUBMITTED".equalsIgnoreCase(existing.getStatus().trim())) {
            throw new IllegalStateException("Bài thi chưa được nộp hoàn tất nên chưa thể xem đáp án và lời giải.");
        }
        List<Question> allQuestions = deduplicateQuestions(questionDAO.getCAUHOI(existing.getExamId()));
        List<ExamResultDetail> savedDetails = examResultDAO.findDetailsByResultId(existing.getId());
        Map<Integer, ExamResultDetail> detailByQid = new LinkedHashMap<>();
        for (ExamResultDetail d : savedDetails) {
            detailByQid.put(d.getQuestionId(), d);
        }

        // Nếu bài nộp trước có phạm vi subset (Practice hoặc Section riêng), chỉ hiển thị đúng câu thuộc lần nộp đó
        List<Question> scopedQuestions;
        if (!detailByQid.isEmpty() && detailByQid.size() < allQuestions.size()) {
            scopedQuestions = allQuestions.stream()
                    .filter(q -> detailByQid.containsKey(q.getId()))
                    .toList();
            if (scopedQuestions.isEmpty()) {
                scopedQuestions = allQuestions;
            }
        } else {
            scopedQuestions = allQuestions;
        }

        Map<String, String> correctAnswers = new LinkedHashMap<>();
        Map<String, String> explanations = new LinkedHashMap<>();
        List<Map<String, Object>> details = new ArrayList<>();
        Map<String, int[]> partStats = new LinkedHashMap<>();

        int openEndedTotal = 0;
        int openEndedSubmitted = 0;
        int listeningTotal = 0;
        int listeningCorrect = 0;
        int readingTotal = 0;
        int readingCorrect = 0;

        for (Question q : scopedQuestions) {
            String qKey = String.valueOf(q.getId());
            String qType = q.getQuestionType() == null ? "MCQ" : q.getQuestionType().trim().toUpperCase(Locale.ROOT);
            String partLabel = q.getPart() != null ? q.getPart() : "Other";
            String explanation = q.getExplanation() == null ? "" : q.getExplanation();
            ExamResultDetail saved = detailByQid.get(q.getId());

            int[] pCounters = partStats.computeIfAbsent(partLabel, k -> new int[]{0, 0, 0});
            pCounters[1]++;

            boolean isOpenEnded = "SPEAKING".equals(qType) || "WRITING".equals(qType);
            explanations.put(qKey, explanation);

            Map<String, Object> detailItem = new LinkedHashMap<>();
            detailItem.put("questionId", q.getId());
            detailItem.put("part", partLabel);
            detailItem.put("questionType", qType);
            detailItem.put("isFlagged", saved != null && saved.isFlagged());
            detailItem.put("explanation", explanation);

            if (!isOpenEnded) {
                String correctAns = q.getCorrectAnswer() == null ? "" : q.getCorrectAnswer().trim().toUpperCase(Locale.ROOT);
                boolean isCorrect = saved != null && saved.isCorrect();
                if (isCorrect) pCounters[0]++;
                if (isListeningPart(partLabel)) {
                    listeningTotal++;
                    if (isCorrect) listeningCorrect++;
                } else {
                    readingTotal++;
                    if (isCorrect) readingCorrect++;
                }
                correctAnswers.put(qKey, correctAns);
                detailItem.put("selectedOption", saved != null ? saved.getSelectedAnswer() : "");
                detailItem.put("correctAnswer", correctAns);
                detailItem.put("isCorrect", isCorrect);
                detailItem.put("gradingStatus", saved != null ? saved.getGradingStatus() : "GRADED");
            } else {
                openEndedTotal++;
                pCounters[2]++;
                correctAnswers.put(qKey, "");
                String respText = saved != null ? saved.getResponseText() : null;
                String audioResp = saved != null ? saved.getAudioResponseUrl() : null;
                if ((respText != null && !respText.isBlank()) || (audioResp != null && !audioResp.isBlank())) {
                    openEndedSubmitted++;
                }
                detailItem.put("selectedOption", "");
                detailItem.put("correctAnswer", null);
                detailItem.put("isCorrect", null);
                detailItem.put("responseText", respText);
                detailItem.put("wordCount", saved != null ? saved.getWordCount() : null);
                detailItem.put("audioResponseUrl", audioResp);
                detailItem.put("recordingDurationSeconds", saved != null ? saved.getRecordingDurationSeconds() : null);
                detailItem.put("gradingStatus", saved != null ? saved.getGradingStatus() : "UNANSWERED");
            }
            details.add(detailItem);
        }

        int lScore = existing.getListeningToeicScore() != null ? existing.getListeningToeicScore() : scale495(listeningCorrect, listeningTotal);
        int rScore = existing.getReadingToeicScore() != null ? existing.getReadingToeicScore() : scale495(readingCorrect, readingTotal);
        int scoreToeic = existing.getTotalQuestions() > 0 && openEndedTotal < scopedQuestions.size()
                ? computeToeicScore(existing.getTotalCorrect(), existing.getTotalQuestions())
                : 0;

        return buildRichSubmitResponse(
                existing.getId(), existing.getExamId(), existing.getScore(), scoreToeic,
                existing.getTotalCorrect(), existing.getTotalQuestions(),
                correctAnswers, explanations, details,
                scopedQuestions, partStats,
                existing.getSectionMode() != null ? existing.getSectionMode() : "FULL_TEST",
                existing.getSkill() != null ? existing.getSkill() : "MIXED",
                listeningCorrect, listeningTotal, lScore,
                readingCorrect, readingTotal, rScore,
                openEndedTotal, openEndedSubmitted, true
        );
    }

    private List<Question> resolveScopedQuestions(
            int examId,
            List<Question> allExamQuestions,
            String normalizedMode,
            String skill,
            List<String> selectedParts,
            List<Integer> explicitQuestionIds,
            PracticeCriteria practiceCriteria) {

        String skillNorm = skill == null ? "" : skill.trim().toUpperCase(Locale.ROOT);
        if (!skillNorm.isEmpty() && !Set.of("ALL", "MIXED", "LISTENING", "READING", "SPEAKING", "WRITING").contains(skillNorm)) {
            throw new IllegalArgumentException("Kỹ năng làm bài không hợp lệ: " + skill);
        }

        List<String> partKeys = normalizeSelectedPartKeys(selectedParts);
        Set<String> examPartKeys = new LinkedHashSet<>();
        Set<String> examQuestionSkills = new LinkedHashSet<>();
        for (Question q : allExamQuestions) {
            String pk = canonicalPartKey(q.getPart(), q.getQuestionType());
            if (pk != null) examPartKeys.add(pk);
            examQuestionSkills.add(resolveQuestionSkill(q));
        }

        if ("FULL_TEST".equals(normalizedMode)) {
            List<ExamSection> configuredSections = examSectionDAO != null ? examSectionDAO.findByExamId(examId) : List.of();
            Set<String> configuredSkills = new LinkedHashSet<>();
            for (ExamSection sec : configuredSections) {
                if (sec.getSkill() != null && !sec.getSkill().isBlank()) {
                    configuredSkills.add(sec.getSkill().trim().toUpperCase(Locale.ROOT));
                }
            }

            if (!skillNorm.isEmpty() && !"ALL".equals(skillNorm) && !"MIXED".equals(skillNorm)) {
                if (!configuredSkills.isEmpty() && !configuredSkills.contains(skillNorm)) {
                    throw new IllegalArgumentException("Đề thi không có phần thi kỹ năng " + skillNorm + ".");
                }
                List<Question> skillScoped = filterByResolvedSkill(allExamQuestions, skillNorm);
                if (skillScoped.isEmpty()) {
                    throw new IllegalArgumentException("Đề thi không có câu hỏi thuộc kỹ năng " + skillNorm + ".");
                }
                if (!partKeys.isEmpty()) {
                    Set<String> skillPartKeys = new LinkedHashSet<>();
                    for (Question q : skillScoped) {
                        String pk = canonicalPartKey(q.getPart(), q.getQuestionType());
                        if (pk != null) skillPartKeys.add(pk);
                    }
                    boolean anyMatchingPart = false;
                    for (String pk : partKeys) {
                        if (!skillNorm.equals(expectedSkillForPartKey(pk))) {
                            throw new IllegalArgumentException("Phần thi " + pk + " không thuộc kỹ năng " + skillNorm + ".");
                        }
                        if (skillPartKeys.contains(pk)) {
                            anyMatchingPart = true;
                        }
                    }
                    if (!anyMatchingPart) {
                        throw new IllegalArgumentException("Danh sách selectedParts không khớp với câu hỏi của đề thi.");
                    }
                }
                if (explicitQuestionIds != null && !explicitQuestionIds.isEmpty()) {
                    Set<Integer> allowedSkillIds = new HashSet<>();
                    for (Question q : skillScoped) {
                        allowedSkillIds.add(q.getId());
                    }
                    for (Integer qid : explicitQuestionIds) {
                        if (!allowedSkillIds.contains(qid)) {
                            throw new IllegalArgumentException("Câu hỏi " + qid + " không thuộc kỹ năng " + skillNorm + " của đề thi.");
                        }
                    }
                }
                // FULL_TEST theo Section luôn chấm đủ toàn bộ câu hỏi của Section từ DB, bỏ qua subset/thứ tự client
                return skillScoped;
            }

            if (!partKeys.isEmpty()) {
                Set<String> coveredSkills = new LinkedHashSet<>();
                for (String pk : partKeys) {
                    if (!examPartKeys.contains(pk)) {
                        throw new IllegalArgumentException("Phần thi '" + pk + "' không tồn tại trong đề thi này.");
                    }
                    coveredSkills.add(expectedSkillForPartKey(pk));
                }
                Set<String> expectedWholeExamSkills = !configuredSkills.isEmpty() ? configuredSkills : examQuestionSkills;
                if (expectedWholeExamSkills.size() > 1 && !coveredSkills.containsAll(expectedWholeExamSkills)) {
                    throw new IllegalArgumentException("Chế độ FULL_TEST toàn bộ đề không cho phép loại bỏ Section khỏi bài làm.");
                }
            }
            // FULL_TEST toàn bộ đề luôn lấy đủ toàn bộ câu hỏi trong DB theo thứ tự order_index
            return allExamQuestions;
        }

        // PRACTICE MODE
        if (!partKeys.isEmpty()) {
            for (String pk : partKeys) {
                if (!examPartKeys.contains(pk)) {
                    throw new IllegalArgumentException("Phần thi '" + pk + "' không có câu hỏi trong đề thi này.");
                }
                if (!skillNorm.isEmpty() && !"ALL".equals(skillNorm) && !"MIXED".equals(skillNorm)
                        && !skillNorm.equals(expectedSkillForPartKey(pk))) {
                    throw new IllegalArgumentException("Phần thi '" + pk + "' không khớp kỹ năng " + skillNorm + ".");
                }
            }
        }

        Integer topicId = practiceCriteria != null ? practiceCriteria.topicId() : null;
        Integer levelId = practiceCriteria != null ? practiceCriteria.levelId() : null;
        Integer limit = practiceCriteria != null ? practiceCriteria.limit() : null;
        List<Integer> issuedQuestionIds = practiceCriteria != null ? practiceCriteria.issuedQuestionIds() : null;

        boolean hasSkillScope = !skillNorm.isEmpty() && !"ALL".equals(skillNorm) && !"MIXED".equals(skillNorm);
        if (partKeys.isEmpty() && !hasSkillScope && topicId == null && levelId == null
                && (issuedQuestionIds == null || issuedQuestionIds.isEmpty())) {
            throw new IllegalArgumentException("Chế độ PRACTICE yêu cầu chọn ít nhất một Part, kỹ năng hoặc bộ lọc luyện tập.");
        }
        if (topicId != null && (topicId < 1 || (topicDAO != null && topicDAO.findById(topicId).isEmpty()))) {
            throw new IllegalArgumentException("Chủ đề luyện tập (topicId) không hợp lệ.");
        }
        if (levelId != null && (levelId < 1 || (levelDAO != null && levelDAO.findById(levelId).isEmpty()))) {
            throw new IllegalArgumentException("Trình độ luyện tập (levelId) không hợp lệ.");
        }
        if (limit != null && limit < 1) {
            throw new IllegalArgumentException("Giới hạn số câu hỏi (limit) phải lớn hơn 0.");
        }

        Set<String> partKeySet = new LinkedHashSet<>(partKeys);
        List<Question> allowedPool = new ArrayList<>();
        for (Question q : allExamQuestions) {
            String pk = canonicalPartKey(q.getPart(), q.getQuestionType());
            if (!partKeySet.isEmpty() && !partKeySet.contains(pk)) {
                continue;
            }
            if (!skillNorm.isEmpty() && !"ALL".equals(skillNorm) && !"MIXED".equals(skillNorm)
                    && !skillNorm.equals(resolveQuestionSkill(q))) {
                continue;
            }
            if (topicId != null && !Objects.equals(q.getTopicId(), topicId)) {
                continue;
            }
            if (levelId != null && !Objects.equals(q.getLevelId(), levelId)) {
                continue;
            }
            allowedPool.add(q);
        }
        if (allowedPool.isEmpty()) {
            throw new IllegalArgumentException("Không có câu hỏi phù hợp trong phạm vi luyện tập đã chọn.");
        }

        if (practiceCriteria != null && practiceCriteria.issuedQuestionIds() != null && !practiceCriteria.issuedQuestionIds().isEmpty()) {
            String normIssuedSkill = practiceCriteria.issuedSkill() == null ? "" : practiceCriteria.issuedSkill().trim().toUpperCase(Locale.ROOT);
            if (!normIssuedSkill.isEmpty() && !"ALL".equals(normIssuedSkill) && !"MIXED".equals(normIssuedSkill)
                    && !normIssuedSkill.equals(skillNorm)) {
                throw new IllegalArgumentException("Kỹ năng luyện tập không khớp với phiên đã khởi tạo.");
            }
            List<String> issuedPartKeys = normalizeSelectedPartKeys(practiceCriteria.issuedParts());
            if (!issuedPartKeys.isEmpty() && !new LinkedHashSet<>(issuedPartKeys).equals(partKeySet)) {
                throw new IllegalArgumentException("Danh sách Part không khớp với phiên luyện tập đã khởi tạo.");
            }
            Set<Integer> issuedSet = new LinkedHashSet<>(practiceCriteria.issuedQuestionIds());
            if (explicitQuestionIds != null && !explicitQuestionIds.isEmpty()) {
                for (Integer qid : explicitQuestionIds) {
                    if (!issuedSet.contains(qid)) {
                        throw new IllegalArgumentException("Câu hỏi " + qid + " không thuộc lượt luyện tập đã được cấp.");
                    }
                }
            }
            List<Question> matchedIssued = allowedPool.stream()
                    .filter(q -> issuedSet.contains(q.getId()))
                    .toList();
            if (matchedIssued.size() != issuedSet.size()) {
                throw new IllegalArgumentException("Tập câu hỏi nộp không khớp với cấu hình luyện tập đã cấp.");
            }
            return matchedIssued;
        }

        if (explicitQuestionIds != null && !explicitQuestionIds.isEmpty()) {
            Set<Integer> allowedPoolIds = new HashSet<>();
            for (Question q : allowedPool) {
                allowedPoolIds.add(q.getId());
            }
            for (Integer qid : explicitQuestionIds) {
                if (!allowedPoolIds.contains(qid)) {
                    throw new IllegalArgumentException("Câu hỏi " + qid + " không thuộc phạm vi Part/Topic/Level luyện tập đã chọn.");
                }
            }
            Set<Integer> distinctExplicit = new LinkedHashSet<>(explicitQuestionIds);
            if (limit != null && distinctExplicit.size() > limit) {
                throw new IllegalArgumentException("Số lượng câu hỏi nộp vượt quá giới hạn đã chọn.");
            }
            return allowedPool.stream()
                    .filter(q -> distinctExplicit.contains(q.getId()))
                    .toList();
        }

        if (limit != null && allowedPool.size() > limit) {
            return sliceRespectingStimulus(allowedPool, limit);
        }
        return allowedPool;
    }

    private void validateSubmissionResponsesAgainstScope(
            List<Question> scopedQuestions,
            Map<String, String> dsDapAnDaChon,
            Map<String, String> writingResponses,
            Map<String, Object> speakingResponses) {

        Map<Integer, Question> scopedById = new LinkedHashMap<>();
        for (Question q : scopedQuestions) {
            scopedById.put(q.getId(), q);
        }

        Set<Integer> seenMcq = new HashSet<>();
        for (String key : dsDapAnDaChon.keySet()) {
            Integer qid = parsePositiveInt(key);
            Question q = qid != null ? scopedById.get(qid) : null;
            if (q == null) {
                throw new IllegalArgumentException("Câu hỏi " + key + " không thuộc phạm vi bài làm đang nộp.");
            }
            String qType = q.getQuestionType() == null ? "MCQ" : q.getQuestionType().trim().toUpperCase(Locale.ROOT);
            if ("SPEAKING".equals(qType) || "WRITING".equals(qType)) {
                throw new IllegalArgumentException("Câu hỏi " + key + " thuộc phần Speaking/Writing, không thể gửi vào đáp án trắc nghiệm.");
            }
            seenMcq.add(qid);
        }

        Set<Integer> seenWriting = new HashSet<>();
        for (String key : writingResponses.keySet()) {
            Integer qid = parsePositiveInt(key);
            Question q = qid != null ? scopedById.get(qid) : null;
            if (q == null || !"WRITING".equalsIgnoreCase(q.getQuestionType())) {
                throw new IllegalArgumentException("Bài viết chứa câu hỏi " + key + " ngoài phạm vi bài làm đang nộp.");
            }
            if (seenMcq.contains(qid)) {
                throw new IllegalArgumentException("Câu hỏi " + key + " bị gửi trùng giữa nhóm trắc nghiệm và Writing.");
            }
            seenWriting.add(qid);
        }

        for (String key : speakingResponses.keySet()) {
            Integer qid = parsePositiveInt(key);
            Question q = qid != null ? scopedById.get(qid) : null;
            if (q == null || !"SPEAKING".equalsIgnoreCase(q.getQuestionType())) {
                throw new IllegalArgumentException("Bản ghi Speaking chứa câu hỏi " + key + " ngoài phạm vi bài làm đang nộp.");
            }
            if (seenMcq.contains(qid) || seenWriting.contains(qid)) {
                throw new IllegalArgumentException("Câu hỏi " + key + " bị gửi trùng giữa nhiều nhóm câu trả lời.");
            }
        }
    }

    private List<Question> filterByResolvedSkill(List<Question> source, String skillUpper) {
        List<Question> filtered = new ArrayList<>();
        for (Question q : source) {
            if (skillUpper.equals(resolveQuestionSkill(q))) {
                filtered.add(q);
            }
        }
        return filtered;
    }

    private List<Question> sliceRespectingStimulus(List<Question> source, int limit) {
        List<Question> result = new ArrayList<>();
        Set<Integer> includedStimuli = new HashSet<>();
        for (Question q : source) {
            if (result.size() < limit) {
                result.add(q);
                if (q.getStimulusId() != null) {
                    includedStimuli.add(q.getStimulusId());
                }
            } else if (q.getStimulusId() != null && includedStimuli.contains(q.getStimulusId())) {
                result.add(q);
            } else {
                break;
            }
        }
        return result;
    }

    private List<String> normalizeSelectedPartKeys(List<String> selectedParts) {
        if (selectedParts == null || selectedParts.isEmpty()) {
            return List.of();
        }
        List<String> keys = new ArrayList<>();
        for (String raw : selectedParts) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String pk = canonicalPartKey(raw, null);
            if (pk == null) {
                throw new IllegalArgumentException("Phần thi không hợp lệ: " + raw);
            }
            if (!keys.contains(pk)) {
                keys.add(pk);
            }
        }
        return keys;
    }

    private String canonicalPartKey(String partRaw, String questionType) {
        if (partRaw != null && !partRaw.isBlank()) {
            String lower = partRaw.trim().toLowerCase(Locale.ROOT);
            if (lower.matches("^part\\s*([1-7])(?:\\s*[:\\-].*)?$")) {
                char digit = lower.replaceFirst("^part\\s*([1-7]).*$", "$1").charAt(0);
                return "part " + digit;
            }
            if ("speaking".equals(lower) || lower.startsWith("toeic speaking")) {
                return "speaking";
            }
            if ("writing".equals(lower) || lower.startsWith("toeic writing")) {
                return "writing";
            }
        }
        if (questionType != null) {
            String upper = questionType.trim().toUpperCase(Locale.ROOT);
            if ("SPEAKING".equals(upper)) return "speaking";
            if ("WRITING".equals(upper)) return "writing";
        }
        return null;
    }

    private String expectedSkillForPartKey(String partKey) {
        return switch (partKey) {
            case "part 1", "part 2", "part 3", "part 4" -> "LISTENING";
            case "part 5", "part 6", "part 7" -> "READING";
            case "speaking" -> "SPEAKING";
            case "writing" -> "WRITING";
            default -> "";
        };
    }

    private String resolveQuestionSkill(Question q) {
        String pk = canonicalPartKey(q.getPart(), q.getQuestionType());
        if (pk != null) {
            String sk = expectedSkillForPartKey(pk);
            if (!sk.isEmpty()) {
                return sk;
            }
        }
        if ("SPEAKING".equalsIgnoreCase(q.getQuestionType())) return "SPEAKING";
        if ("WRITING".equalsIgnoreCase(q.getQuestionType())) return "WRITING";
        return isListeningPart(q.getPart()) ? "LISTENING" : "READING";
    }

    private Integer parsePositiveInt(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            int v = Integer.parseInt(text.trim());
            return v > 0 ? v : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String resolveSubmissionSkill(String explicitSkill, List<Question> questions) {
        if (explicitSkill != null && !explicitSkill.isBlank()) {
            return explicitSkill.trim().toUpperCase(Locale.ROOT);
        }
        boolean hasL = false, hasR = false, hasS = false, hasW = false;
        for (Question q : questions) {
            String p = q.getPart() == null ? "" : q.getPart().toLowerCase(Locale.ROOT);
            if (isListeningPart(p)) hasL = true;
            else if (p.contains("speaking")) hasS = true;
            else if (p.contains("writing")) hasW = true;
            else hasR = true;
        }
        int count = (hasL ? 1 : 0) + (hasR ? 1 : 0) + (hasS ? 1 : 0) + (hasW ? 1 : 0);
        if (count == 1) {
            if (hasL) return "LISTENING";
            if (hasR) return "READING";
            if (hasS) return "SPEAKING";
            if (hasW) return "WRITING";
        }
        return "MIXED";
    }

    private boolean isListeningPart(String part) {
        if (part == null) return false;
        String lower = part.toLowerCase(Locale.ROOT);
        return lower.startsWith("part 1") || lower.startsWith("part 2") || lower.startsWith("part 3") || lower.startsWith("part 4");
    }

    private List<Question> deduplicateQuestions(List<Question> rawQuestions) {
        Map<Integer, Question> uniqueById = new LinkedHashMap<>();
        for (Question q : rawQuestions) {
            if (q != null && q.getId() != null) {
                uniqueById.putIfAbsent(q.getId(), q);
            }
        }
        return new ArrayList<>(uniqueById.values());
    }

    private int scale495(int correct, int total) {
        if (total <= 0) return 0;
        int raw = (int) Math.round(((double) correct / total) * 495);
        return Math.min(495, Math.max(0, raw));
    }

    private int computeToeicScore(int totalCorrect, int totalQuestions) {
        if (totalQuestions <= 0) {
            return 0;
        }
        int scoreToeic = (int) Math.round(((double) totalCorrect / totalQuestions) * 990);
        return Math.min(990, Math.max(0, scoreToeic));
    }

    private Map<String, Object> buildRichSubmitResponse(
            int resultId,
            int examId,
            double score,
            int scoreToeic,
            int totalCorrect,
            int totalQuestions,
            Map<String, String> correctAnswers,
            Map<String, String> explanations,
            List<Map<String, Object>> details,
            List<Question> scopedQuestions,
            Map<String, int[]> partStats,
            String sectionMode,
            String skill,
            int listeningCorrect,
            int listeningTotal,
            int listeningToeic,
            int readingCorrect,
            int readingTotal,
            int readingToeic,
            int openEndedTotal,
            int openEndedSubmitted,
            boolean duplicateIgnored) {

        List<Map<String, Object>> partBreakdown = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : partStats.entrySet()) {
            int[] c = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("part", entry.getKey());
            row.put("correct", c[0]);
            row.put("total", c[1]);
            row.put("openEndedCount", c[2]);
            row.put("accuracy", c[1] > c[2] ? Math.round(((double) c[0] / (c[1] - c[2])) * 100) : null);
            partBreakdown.add(row);
        }

        Set<Integer> stimIds = new LinkedHashSet<>();
        for (Question q : scopedQuestions) {
            if (q.getStimulusId() != null) {
                stimIds.add(q.getStimulusId());
            }
        }
        List<ReviewStimulusDto> reviewStimuli = (stimulusDAO != null && !stimIds.isEmpty())
                ? stimulusDAO.findByIds(stimIds).stream().map(QuestionDtoMapper::toReviewStimulusDto).toList()
                : List.of();
        List<ReviewQuestionDto> reviewQuestions = scopedQuestions.stream()
                .map(QuestionDtoMapper::toReviewDto)
                .toList();

        Map<String, Object> gradingSummary = new LinkedHashMap<>();
        int mcqTotal = scopedQuestions.size() - openEndedTotal;
        gradingSummary.put("hasMcq", mcqTotal > 0);
        gradingSummary.put("mcqCorrect", totalCorrect);
        gradingSummary.put("mcqTotal", mcqTotal);
        gradingSummary.put("listeningCorrect", listeningCorrect);
        gradingSummary.put("listeningTotal", listeningTotal);
        gradingSummary.put("listeningToeicScore", listeningToeic);
        gradingSummary.put("readingCorrect", readingCorrect);
        gradingSummary.put("readingTotal", readingTotal);
        gradingSummary.put("readingToeicScore", readingToeic);
        gradingSummary.put("openEndedTotal", openEndedTotal);
        gradingSummary.put("openEndedSubmitted", openEndedSubmitted);
        gradingSummary.put("selfEvaluationOnly", mcqTotal == 0 && openEndedTotal > 0);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("resultId", resultId);
        res.put("examId", examId);
        res.put("sectionMode", sectionMode);
        res.put("skill", skill);
        res.put("score", score);
        res.put("scoreToeic", scoreToeic);
        res.put("totalCorrect", totalCorrect);
        res.put("totalQuestions", totalQuestions);
        res.put("correctAnswers", correctAnswers);
        res.put("explanations", explanations);
        res.put("details", details);
        res.put("partBreakdown", partBreakdown);
        res.put("gradingSummary", gradingSummary);
        res.put("reviewQuestions", reviewQuestions);
        res.put("reviewStimuli", reviewStimuli);
        if (duplicateIgnored) {
            res.put("duplicateIgnored", true);
        }
        res.put("message", mcqTotal == 0 && openEndedTotal > 0
                ? "Đã lưu bài làm Speaking/Writing để tự đánh giá với bài mẫu và rubric!"
                : "Nộp bài và chấm điểm thành công!");
        return res;
    }
}
