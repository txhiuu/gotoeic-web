package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.SpeakingSubmissionDAO;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.dto.ExamInfoResponse;
import com.nhom5.toeicbackend.model.Question;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.nhom5.toeicbackend.model.SpeakingSubmission;
import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.NopBaiService;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import java.util.*;

@RestController
@RequestMapping({"/api/exam", "/api/nopbai"})
public class NopBaiController {

    private static final Set<String> VALID_ANSWERS = Set.of("A", "B", "C", "D", "-");

    @Autowired
    private NopBaiService nopBaiService;

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired
    private UserDAO userDAO;

    @Autowired(required = false)
    private SpeakingSubmissionDAO speakingSubmissionDAO;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    public NopBaiController() {}

    public NopBaiController(NopBaiService nopBaiService) {
        this.nopBaiService = nopBaiService;
    }

    @GetMapping({"/info/{examId}", "/layThongTinNopBai/{examId}"})
    @ApiResponse(
            responseCode = "200",
            description = "Thông tin đề thi và câu hỏi an toàn cho người học",
            content = @Content(schema = @Schema(implementation = ExamInfoResponse.class))
    )
    public ResponseEntity<?> layThongTinNopBai(@PathVariable("examId") int examId) {
        Optional<com.nhom5.toeicbackend.model.Exam> examOpt = examId < 1 ? Optional.empty() : examDAO.findById(examId);
        if (examOpt.isEmpty() || !Boolean.TRUE.equals(examOpt.get().getIsPublic())) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi công khai có id = " + examId);
        }
        ExamInfoResponse dto = nopBaiService.layThongTinNopBaiDto(examId);
        if (dto != null) {
            return ResponseEntity.ok(dto);
        }
        return ResponseEntity.ok(nopBaiService.layThongTinNopBai(examId));
    }

    @PostMapping({"/submit", "/nopBai"})
    public ResponseEntity<?> nopBai(
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {
        Integer authenticatedUserId = resolveActiveUserId(request);
        if (authenticatedUserId == null) {
            return error(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập trước khi nộp bài hoặc phiên đã hết hạn.");
        }
        if (payload == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu nộp bài không được để trống.");
        }

        if (payload.containsKey("userId") && payload.get("userId") != null) {
            Integer requestedUserId = toInteger(payload.get("userId"));
            if (requestedUserId == null || !requestedUserId.equals(authenticatedUserId)) {
                return error(HttpStatus.FORBIDDEN, "Không thể nộp bài thay cho tài khoản khác.");
            }
        }

        Integer examId = toInteger(payload.containsKey("examId") ? payload.get("examId") : payload.get("maBaiLam"));
        Optional<com.nhom5.toeicbackend.model.Exam> examOpt = (examId == null || examId < 1)
                ? Optional.empty()
                : examDAO.findById(examId);
        if (examOpt.isEmpty() || !Boolean.TRUE.equals(examOpt.get().getIsPublic())) {
            return error(HttpStatus.NOT_FOUND, "Đề thi không tồn tại, chưa được công khai hoặc mã đề không hợp lệ.");
        }

        List<Question> examQuestions = questionDAO.getCAUHOI(examId);
        if (examQuestions.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Đề thi chưa có câu hỏi để chấm điểm.");
        }

        Map<String, Question> questionById = new LinkedHashMap<>();
        for (Question q : examQuestions) {
            questionById.put(String.valueOf(q.getId()), q);
        }

        boolean isAutoSubmit = isTruthy(payload.get("autoSubmit"));
        String rawMode = payload.get("sectionMode") != null ? String.valueOf(payload.get("sectionMode")).trim() : "";
        String sectionMode;
        if (rawMode.isEmpty() || "FULL_TEST".equalsIgnoreCase(rawMode)) {
            sectionMode = "FULL_TEST";
        } else if ("PRACTICE".equalsIgnoreCase(rawMode)) {
            sectionMode = "PRACTICE";
        } else {
            return error(HttpStatus.BAD_REQUEST, "Chế độ làm bài (sectionMode) không hợp lệ.");
        }

        String skill = payload.get("skill") != null ? String.valueOf(payload.get("skill")).trim() : null;
        Object rawSelectedParts = payload.get("selectedParts");
        if (rawSelectedParts != null && !(rawSelectedParts instanceof Collection<?>) && !(rawSelectedParts instanceof String)) {
            return error(HttpStatus.BAD_REQUEST, "Danh sách selectedParts không hợp lệ.");
        }
        List<String> selectedParts = toStringList(rawSelectedParts);

        Integer topicId = null;
        if (payload.containsKey("topicId") && payload.get("topicId") != null && !String.valueOf(payload.get("topicId")).isBlank()) {
            topicId = toInteger(payload.get("topicId"));
            if (topicId == null || topicId < 1) {
                return error(HttpStatus.BAD_REQUEST, "topicId không hợp lệ.");
            }
        }
        Integer levelId = null;
        if (payload.containsKey("levelId") && payload.get("levelId") != null && !String.valueOf(payload.get("levelId")).isBlank()) {
            levelId = toInteger(payload.get("levelId"));
            if (levelId == null || levelId < 1) {
                return error(HttpStatus.BAD_REQUEST, "levelId không hợp lệ.");
            }
        }
        Integer limit = null;
        if (payload.containsKey("limit") && payload.get("limit") != null && !String.valueOf(payload.get("limit")).isBlank()) {
            limit = toInteger(payload.get("limit"));
            if (limit == null || limit < 1) {
                return error(HttpStatus.BAD_REQUEST, "Giới hạn số câu hỏi (limit) phải là số nguyên dương.");
            }
        }

        String practiceToken = payload.get("practiceToken") != null ? String.valueOf(payload.get("practiceToken")).trim() : null;
        NopBaiService.PracticeCriteria practiceCriteria = null;
        if ("PRACTICE".equals(sectionMode)) {
            List<Integer> issuedIds = null;
            List<String> issuedParts = null;
            String issuedSkill = null;
            if (practiceToken != null && !practiceToken.isEmpty()) {
                AuthSessionHelper.IssuedPracticeScope issued = AuthSessionHelper.findPracticeScope(request, practiceToken);
                if (issued == null || !Objects.equals(issued.examId(), examId)) {
                    return error(HttpStatus.BAD_REQUEST, "Phiên luyện tập (practiceToken) không hợp lệ hoặc không khớp đề thi.");
                }
                if (topicId != null && !Objects.equals(topicId, issued.topicId())) {
                    return error(HttpStatus.BAD_REQUEST, "topicId không khớp với lượt luyện tập đã khởi tạo.");
                }
                if (levelId != null && !Objects.equals(levelId, issued.levelId())) {
                    return error(HttpStatus.BAD_REQUEST, "levelId không khớp với lượt luyện tập đã khởi tạo.");
                }
                if (limit != null && issued.limit() != null && !Objects.equals(limit, issued.limit())) {
                    return error(HttpStatus.BAD_REQUEST, "Số lượng câu không khớp với lượt luyện tập đã khởi tạo.");
                }
                if (topicId == null) topicId = issued.topicId();
                if (levelId == null) levelId = issued.levelId();
                if (limit == null) limit = issued.limit();
                issuedIds = issued.questionIds();
                issuedParts = issued.parts();
                issuedSkill = issued.skill();
            }
            if (topicId != null || levelId != null || limit != null || (issuedIds != null && !issuedIds.isEmpty())) {
                practiceCriteria = new NopBaiService.PracticeCriteria(
                        topicId, levelId, limit, issuedIds, issuedParts, issuedSkill
                );
            }
        }

        Object rawQuestionIds = payload.get("questionIds");
        if (rawQuestionIds != null && !(rawQuestionIds instanceof Collection<?>)) {
            return error(HttpStatus.BAD_REQUEST, "Danh sách questionIds phải là mảng số nguyên hợp lệ.");
        }
        List<Integer> explicitQuestionIds = new ArrayList<>();
        if (rawQuestionIds instanceof Collection<?> rawQids) {
            for (Object item : rawQids) {
                Integer qid = toInteger(item);
                if (qid == null || !questionById.containsKey(String.valueOf(qid))) {
                    return error(HttpStatus.BAD_REQUEST, "Câu hỏi " + item + " không thuộc đề thi này.");
                }
                explicitQuestionIds.add(qid);
            }
        }

        boolean hasAnswersKey = payload.containsKey("answers") || payload.containsKey("dsDapAnDaChon");
        Object answerObject = payload.containsKey("answers") ? payload.get("answers") : payload.get("dsDapAnDaChon");

        Map<String, String> writingResponses = toWritingMap(payload.get("writingResponses"), questionById);
        if (writingResponses == null) {
            return error(HttpStatus.BAD_REQUEST, "Danh sách bài viết Writing không hợp lệ hoặc chứa câu hỏi sai đề.");
        }
        Map<String, Object> speakingResponses = toSpeakingMap(payload.get("speakingResponses"), questionById);
        if (speakingResponses == null) {
            return error(HttpStatus.BAD_REQUEST, "Danh sách bản ghi Speaking không hợp lệ hoặc chứa câu hỏi sai đề.");
        }
        ResponseEntity<Map<String, Object>> speakingOwnerError = validateSpeakingOwnership(
                speakingResponses, authenticatedUserId, examId);
        if (speakingOwnerError != null) {
            return speakingOwnerError;
        }

        boolean hasOpenEndedResponses = hasNonEmptyWriting(writingResponses) || !speakingResponses.isEmpty()
                || "SPEAKING".equalsIgnoreCase(skill) || "WRITING".equalsIgnoreCase(skill);

        Map<?, ?> rawAnswers;
        if (answerObject == null) {
            if (!isAutoSubmit && !hasOpenEndedResponses) {
                return error(HttpStatus.BAD_REQUEST, hasAnswersKey
                        ? "Danh sách câu trả lời không hợp lệ."
                        : "Vui lòng gửi danh sách câu trả lời.");
            }
            rawAnswers = Collections.emptyMap();
        } else if (answerObject instanceof Map<?, ?> parsedMap) {
            rawAnswers = parsedMap;
        } else {
            return error(HttpStatus.BAD_REQUEST, "Danh sách câu trả lời phải là đối tượng JSON hợp lệ.");
        }

        Map<String, String> answers = new LinkedHashMap<>();
        int answeredCount = 0;
        for (Map.Entry<?, ?> entry : rawAnswers.entrySet()) {
            String questionId = String.valueOf(entry.getKey()).trim();
            Question q = questionById.get(questionId);
            if (q == null) {
                return error(HttpStatus.BAD_REQUEST, "Câu hỏi " + questionId + " không thuộc đề thi này.");
            }
            if ("SPEAKING".equalsIgnoreCase(q.getQuestionType()) || "WRITING".equalsIgnoreCase(q.getQuestionType())) {
                return error(HttpStatus.BAD_REQUEST, "Câu hỏi " + questionId + " thuộc dạng Speaking/Writing, không thể gửi vào đáp án trắc nghiệm.");
            }
            String answer = entry.getValue() == null ? "" : String.valueOf(entry.getValue()).trim().toUpperCase(Locale.ROOT);
            if (!VALID_ANSWERS.contains(answer)) {
                return error(HttpStatus.BAD_REQUEST, "Đáp án câu " + questionId + " phải là A, B, C, D hoặc dấu - nếu bỏ qua.");
            }
            if (!"-".equals(answer)) {
                answeredCount++;
            }
            answers.put(questionId, answer);
        }

        String attemptKey = payload.get("attemptKey") != null ? String.valueOf(payload.get("attemptKey")).trim() : null;
        String resolvedAttemptKey = (attemptKey == null || attemptKey.isBlank()) ? "default_exam_" + examId : attemptKey;
        boolean hasSavedSpeakingInDb = speakingSubmissionDAO != null
                && !speakingSubmissionDAO.findByUserExamAndAttempt(authenticatedUserId, examId, resolvedAttemptKey).isEmpty();

        boolean hasWritingContent = hasNonEmptyWriting(writingResponses);
        boolean hasSpeakingContent = !speakingResponses.isEmpty() || hasSavedSpeakingInDb;
        if (answeredCount == 0 && !hasWritingContent && !hasSpeakingContent && !isAutoSubmit) {
            return error(HttpStatus.BAD_REQUEST, "Không thể nộp bài trắng. Hãy trả lời ít nhất một câu.");
        }

        Object rawFlagged = payload.get("flaggedIds");
        if (rawFlagged != null && !(rawFlagged instanceof Collection<?>)) {
            return error(HttpStatus.BAD_REQUEST, "Danh sách flaggedIds phải là mảng số nguyên hợp lệ.");
        }
        Set<Integer> flaggedIds = new LinkedHashSet<>();
        if (rawFlagged instanceof Collection<?> rawFlaggedList) {
            for (Object item : rawFlaggedList) {
                Integer fid = toInteger(item);
                if (fid == null) {
                    return error(HttpStatus.BAD_REQUEST, "Danh sách flaggedIds chứa giá trị không hợp lệ.");
                }
                if (questionById.containsKey(String.valueOf(fid))) {
                    flaggedIds.add(fid);
                }
            }
        }

        Object rawDuration = payload.get("durationSeconds");
        Integer durationSeconds = toInteger(rawDuration);
        if (rawDuration != null && (durationSeconds == null || durationSeconds < 0)) {
            return error(HttpStatus.BAD_REQUEST, "durationSeconds phải là số nguyên không âm.");
        }
        String draftKey = payload.get("draftKey") != null ? String.valueOf(payload.get("draftKey")).trim() : null;
        String submissionId = payload.get("submissionId") != null ? String.valueOf(payload.get("submissionId")).trim() : null;

        try {
            Map<String, Object> result = nopBaiService.nopBaiFull(
                    examId, authenticatedUserId, answers, submissionId,
                    sectionMode, skill, selectedParts, explicitQuestionIds,
                    durationSeconds, flaggedIds, writingResponses, speakingResponses,
                    attemptKey, draftKey, practiceCriteria
            );
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException badArg) {
            return error(HttpStatus.BAD_REQUEST, badArg.getMessage());
        } catch (DuplicateKeyException duplicateEx) {
            Map<String, Object> existing = nopBaiService.findExistingSubmissionResult(examId, authenticatedUserId, submissionId);
            if (existing != null) {
                return ResponseEntity.ok(existing);
            }
            throw duplicateEx;
        }
    }

    private Map<String, String> toWritingMap(Object obj, Map<String, Question> questionById) {
        if (obj == null) return Collections.emptyMap();
        if (!(obj instanceof Map<?, ?> raw)) return null;
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            String qid = String.valueOf(e.getKey()).trim();
            Question q = questionById.get(qid);
            if (q == null || !"WRITING".equalsIgnoreCase(q.getQuestionType())) {
                return null;
            }
            out.put(qid, e.getValue() == null ? "" : String.valueOf(e.getValue()));
        }
        return out;
    }

    private Map<String, Object> toSpeakingMap(Object obj, Map<String, Question> questionById) {
        if (obj == null) return Collections.emptyMap();
        if (!(obj instanceof Map<?, ?> raw)) return null;
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            String qid = String.valueOf(e.getKey()).trim();
            Question q = questionById.get(qid);
            if (q == null || !"SPEAKING".equalsIgnoreCase(q.getQuestionType())) {
                return null;
            }
            if (e.getValue() != null) {
                out.put(qid, e.getValue());
            }
        }
        return out;
    }

    private boolean hasNonEmptyWriting(Map<String, String> map) {
        return map != null && map.values().stream().anyMatch(v -> v != null && !v.trim().isEmpty());
    }

    private List<String> toStringList(Object obj) {
        if (obj == null) return List.of();
        List<String> out = new ArrayList<>();
        if (obj instanceof Collection<?> col) {
            for (Object item : col) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    out.add(String.valueOf(item).trim());
                }
            }
        } else if (obj instanceof String s && !s.isBlank()) {
            for (String token : s.split(",")) {
                if (!token.isBlank()) out.add(token.trim());
            }
        }
        return out;
    }

    private boolean isTruthy(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof String s) return "true".equalsIgnoreCase(s.trim());
        return false;
    }

    private Integer toInteger(Object value) {
        if (value instanceof Integer i) return i;
        if (value instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return l.intValue();
        if (value instanceof String text) {
            try { return Integer.parseInt(text.trim()); } catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    private Integer resolveActiveUserId(HttpServletRequest request) {
        if (sessionAuthService != null) {
            return sessionAuthService.resolveActiveSessionUserId(request);
        }
        if (request == null) {
            return null;
        }
        HttpSession session = request.getSession(false);
        Object val = session != null ? session.getAttribute("userId") : null;
        if (!(val instanceof Integer uid)) {
            return null;
        }
        Optional<User> currentUserOpt = userDAO.findById(uid);
        if (currentUserOpt.isEmpty() || !currentUserOpt.get().getIsActive()) {
            return null;
        }
        return uid;
    }

    private ResponseEntity<Map<String, Object>> validateSpeakingOwnership(
            Map<String, Object> speakingResponses,
            int authenticatedUserId,
            int examId) {
        for (Object val : speakingResponses.values()) {
            String audioUrl = null;
            if (val instanceof String s) {
                audioUrl = s.trim();
            } else if (val instanceof Map<?, ?> spkMap && spkMap.get("audioUrl") != null) {
                audioUrl = String.valueOf(spkMap.get("audioUrl")).trim();
            }
            if (audioUrl == null || audioUrl.isBlank()) {
                continue;
            }
            if (!audioUrl.startsWith("/api/media/recordings/")) {
                return error(HttpStatus.BAD_REQUEST, "Đường dẫn bản ghi Speaking không hợp lệ.");
            }
            String fileName = audioUrl.substring("/api/media/recordings/".length());
            int qIdx = fileName.indexOf('?');
            if (qIdx >= 0) {
                fileName = fileName.substring(0, qIdx);
            }
            if (fileName.isBlank() || fileName.contains("..") || fileName.contains("/") || speakingSubmissionDAO == null) {
                return error(HttpStatus.FORBIDDEN, "Bạn không có quyền sử dụng bản ghi Speaking này.");
            }
            Optional<SpeakingSubmission> subOpt = speakingSubmissionDAO.findByStorageFileName(fileName);
            if (subOpt.isEmpty() || subOpt.get().getUserId() != authenticatedUserId) {
                return error(HttpStatus.FORBIDDEN, "Bạn không có quyền sử dụng bản ghi Speaking của tài khoản khác.");
            }
            if (subOpt.get().getExamId() != examId) {
                return error(HttpStatus.BAD_REQUEST, "Bản ghi Speaking không thuộc đề thi này.");
            }
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("success", false, "message", message));
    }
}
