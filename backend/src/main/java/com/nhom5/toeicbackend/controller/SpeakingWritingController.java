package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dao.*;
import com.nhom5.toeicbackend.dto.JsonUtil;
import com.nhom5.toeicbackend.model.*;
import com.nhom5.toeicbackend.service.MediaStorageService;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;

@RestController
@RequestMapping({"/api/exam", "/api/nopbai"})
public class SpeakingWritingController {

    private static final Set<String> ALLOWED_AUDIO_EXTENSIONS = Set.of("webm", "ogg", "mp4", "m4a", "wav", "mp3");
    private static final long MAX_RECORDING_BYTES = 15L * 1024L * 1024L;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Autowired
    private UserDAO userDAO;

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired
    private SpeakingSubmissionDAO speakingSubmissionDAO;

    @Autowired
    private WritingSubmissionDAO writingSubmissionDAO;

    @Autowired
    private ExamDraftDAO examDraftDAO;

    @Autowired
    private MediaAssetDAO mediaAssetDAO;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @Autowired(required = false)
    private MediaStorageService mediaStorageService;

    @PostMapping(value = "/speaking/upload-recording", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadSpeakingRecording(
            @RequestParam("file") MultipartFile file,
            @RequestParam("examId") int examId,
            @RequestParam("questionId") int questionId,
            @RequestParam(value = "attemptKey", required = false) String attemptKey,
            @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds,
            @RequestParam(value = "userId", required = false) Integer requestedUserId,
            HttpServletRequest request) {

        Integer authenticatedUserId = resolveActiveUserId(request);
        if (authenticatedUserId == null) {
            return error(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để thực hiện thao tác này.");
        }
        if (requestedUserId != null && !requestedUserId.equals(authenticatedUserId)) {
            return error(HttpStatus.FORBIDDEN, "Không thể tải bản ghi Speaking thay cho tài khoản khác.");
        }

        if (file == null || file.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Tệp ghi âm không được để trống.");
        }
        if (file.getSize() > MAX_RECORDING_BYTES) {
            return error(HttpStatus.BAD_REQUEST, "Dung lượng bản ghi tối đa 15MB.");
        }
        Optional<Exam> examOpt = examId < 1 ? Optional.empty() : examDAO.findById(examId);
        if (examOpt.isEmpty() || !Boolean.TRUE.equals(examOpt.get().getIsPublic())) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi công khai có id = " + examId);
        }
        Question question = questionDAO.getQuestionById(questionId);
        if (question == null || !"SPEAKING".equalsIgnoreCase(question.getQuestionType())) {
            return error(HttpStatus.BAD_REQUEST, "Câu hỏi không tồn tại hoặc không thuộc dạng Speaking.");
        }
        if (!belongsToExam(examId, questionId)) {
            return error(HttpStatus.BAD_REQUEST, "Câu hỏi không thuộc đề thi đã chọn.");
        }

        String rawContentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "audio/webm";
        String ext = resolveAudioExtension(file.getOriginalFilename(), rawContentType);
        if (!ALLOWED_AUDIO_EXTENSIONS.contains(ext)) {
            return error(HttpStatus.BAD_REQUEST, "Định dạng ghi âm không hợp lệ (hỗ trợ webm, ogg, mp4, m4a, wav, mp3).");
        }

        String cleanMime = rawContentType.contains(";") ? rawContentType.substring(0, rawContentType.indexOf(';')).trim() : rawContentType;
        if (!cleanMime.startsWith("audio/") && !"video/webm".equals(cleanMime)) {
            return error(HttpStatus.BAD_REQUEST, "Loại tệp MIME không phải âm thanh hợp lệ.");
        }
        if ("video/webm".equals(cleanMime)) {
            cleanMime = "audio/webm";
        }

        String normalizedAttempt = normalizeAttemptKey(attemptKey, examId);
        String storageFileName = "spk_u" + authenticatedUserId + "_e" + examId + "_q" + questionId + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;
        String objectKey = "speaking-recordings/" + storageFileName;
        try {
            if (mediaStorageService != null) {
                mediaStorageService.store(objectKey, file.getBytes(), cleanMime);
            } else {
                Path dirPath = Paths.get(uploadDir, "speaking-recordings").toAbsolutePath().normalize();
                Files.createDirectories(dirPath);
                Path targetPath = dirPath.resolve(storageFileName).normalize();
                if (!targetPath.startsWith(dirPath)) {
                    return error(HttpStatus.BAD_REQUEST, "Tên tệp không hợp lệ.");
                }
                Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu tệp ghi âm trên máy chủ.");
        }

        String audioUrl = "/api/media/recordings/" + storageFileName;

        try {
            MediaAsset asset = new MediaAsset();
            asset.setAssetCode("REC_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
            asset.setMediaType("RECORDING");
            asset.setFilePath(audioUrl);
            asset.setMimeType(cleanMime);
            asset.setFileSize(file.getSize());
            asset.setDurationSeconds(durationSeconds);
            asset.setUploadedBy(authenticatedUserId);
            mediaAssetDAO.save(asset);

            SpeakingSubmission sub = new SpeakingSubmission();
            sub.setUserId(authenticatedUserId);
            sub.setExamId(examId);
            sub.setQuestionId(questionId);
            sub.setAttemptKey(normalizedAttempt);
            sub.setAudioUrl(audioUrl);
            sub.setStorageFileName(storageFileName);
            sub.setMimeType(cleanMime);
            sub.setFileSize(file.getSize());
            sub.setDurationSeconds(durationSeconds != null ? Math.max(0, durationSeconds) : 0);
            SpeakingSubmission saved = speakingSubmissionDAO.upsert(sub);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", "Lưu bản ghi Speaking thành công!");
            body.put("recordingId", saved.getId());
            body.put("questionId", questionId);
            body.put("attemptKey", normalizedAttempt);
            body.put("audioUrl", audioUrl);
            body.put("durationSeconds", saved.getDurationSeconds());
            body.put("fileSize", saved.getFileSize());
            return ResponseEntity.ok(body);
        } catch (RuntimeException ex) {
            if (mediaStorageService != null) {
                mediaStorageService.deleteQuietly(objectKey);
            }
            throw ex;
        }
    }

    @PostMapping("/writing/save-draft")
    public ResponseEntity<Map<String, Object>> saveWritingDraft(
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {

        Integer authenticatedUserId = resolveActiveUserId(request);
        if (authenticatedUserId == null) {
            return error(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để thực hiện thao tác này.");
        }
        if (payload == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu bài viết không được để trống.");
        }
        if (hasMismatchedUserId(payload, authenticatedUserId)) {
            return error(HttpStatus.FORBIDDEN, "Không thể lưu nháp Writing cho tài khoản khác.");
        }

        Integer examId = toInt(payload.get("examId"));
        Integer questionId = toInt(payload.get("questionId"));
        String attemptKey = payload.get("attemptKey") != null ? String.valueOf(payload.get("attemptKey")) : null;
        String responseText = payload.get("responseText") != null ? String.valueOf(payload.get("responseText")) : "";

        Optional<Exam> examOpt = (examId == null || examId < 1) ? Optional.empty() : examDAO.findById(examId);
        if (examOpt.isEmpty() || !Boolean.TRUE.equals(examOpt.get().getIsPublic())) {
            return error(HttpStatus.NOT_FOUND, "Đề thi không tồn tại hoặc chưa được công khai.");
        }
        Question q = questionId != null ? questionDAO.getQuestionById(questionId) : null;
        if (q == null || !"WRITING".equalsIgnoreCase(q.getQuestionType())) {
            return error(HttpStatus.BAD_REQUEST, "Câu hỏi không thuộc phần Writing.");
        }
        if (!belongsToExam(examId, questionId)) {
            return error(HttpStatus.BAD_REQUEST, "Câu hỏi không thuộc đề thi đã chọn.");
        }

        int wordCount = countWords(responseText);
        WritingSubmission sub = new WritingSubmission();
        sub.setUserId(authenticatedUserId);
        sub.setExamId(examId);
        sub.setQuestionId(questionId);
        sub.setAttemptKey(normalizeAttemptKey(attemptKey, examId));
        sub.setResponseText(responseText);
        sub.setWordCount(wordCount);
        sub.setIsDraft(true);
        WritingSubmission saved = writingSubmissionDAO.upsert(sub);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("questionId", questionId);
        body.put("wordCount", saved.getWordCount());
        body.put("attemptKey", saved.getAttemptKey());
        body.put("message", "Đã lưu nháp bài viết.");
        return ResponseEntity.ok(body);
    }

    @GetMapping("/{examId}/draft")
    public ResponseEntity<Map<String, Object>> getDraft(
            @PathVariable("examId") int examId,
            @RequestParam(value = "draftKey", defaultValue = "FULL_TEST_ALL") String draftKey,
            @RequestParam(value = "userId", required = false) Integer requestedUserId,
            HttpServletRequest request) {
        Integer authenticatedUserId = resolveActiveUserId(request);
        if (authenticatedUserId == null) {
            return error(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để thực hiện thao tác này.");
        }
        if (requestedUserId != null && !requestedUserId.equals(authenticatedUserId)) {
            return error(HttpStatus.FORBIDDEN, "Không thể xem nháp bài làm của tài khoản khác.");
        }
        Optional<Exam> examOpt = examId < 1 ? Optional.empty() : examDAO.findById(examId);
        boolean isAdmin = sessionAuthService != null && sessionAuthService.isAdmin(request);
        if (examOpt.isEmpty() || (!Boolean.TRUE.equals(examOpt.get().getIsPublic()) && !isAdmin)) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi công khai.");
        }

        Optional<ExamDraft> draftOpt = examDraftDAO.findByUserExamAndKey(authenticatedUserId, examId, draftKey);
        if (draftOpt.isEmpty()) {
            return ResponseEntity.ok(Map.of("success", true, "found", false));
        }
        ExamDraft d = draftOpt.get();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("found", true);
        body.put("draftKey", d.getDraftKey());
        body.put("skill", d.getSkill());
        body.put("sectionMode", d.getSectionMode());
        body.put("selectedParts", JsonUtil.parseStringListOrEmpty(d.getSelectedParts()));
        body.put("answers", Optional.ofNullable(JsonUtil.parseObjectOrNull(d.getAnswersJson())).orElse(Map.of()));
        body.put("flaggedIds", JsonUtil.parseIntegerListOrEmpty(d.getFlaggedJson()));
        body.put("currentIndex", d.getCurrentIndex());
        body.put("remainingSeconds", d.getRemainingSeconds());
        body.put("updatedAt", d.getUpdatedAt());
        return ResponseEntity.ok(body);
    }

    @PutMapping("/{examId}/draft")
    public ResponseEntity<Map<String, Object>> saveDraft(
            @PathVariable("examId") int examId,
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {
        Integer authenticatedUserId = resolveActiveUserId(request);
        if (authenticatedUserId == null) {
            return error(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để thực hiện thao tác này.");
        }
        Optional<Exam> examOpt = examDAO.findById(examId);
        if (examOpt.isEmpty() || !Boolean.TRUE.equals(examOpt.get().getIsPublic())) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi công khai.");
        }
        if (payload == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu lưu nháp không hợp lệ.");
        }
        if (hasMismatchedUserId(payload, authenticatedUserId)) {
            return error(HttpStatus.FORBIDDEN, "Không thể lưu nháp bài làm thay cho tài khoản khác.");
        }

        String draftKey = payload.get("draftKey") != null ? String.valueOf(payload.get("draftKey")).trim() : "FULL_TEST_ALL";
        if (draftKey.isEmpty()) draftKey = "FULL_TEST_ALL";

        ExamDraft draft = new ExamDraft();
        draft.setUserId(authenticatedUserId);
        draft.setExamId(examId);
        draft.setDraftKey(draftKey);
        draft.setSkill(payload.get("skill") != null ? String.valueOf(payload.get("skill")) : null);
        draft.setSectionMode(payload.get("sectionMode") != null ? String.valueOf(payload.get("sectionMode")) : "FULL_TEST");
        draft.setSelectedParts(JsonUtil.toJson(payload.get("selectedParts")));
        draft.setAnswersJson(JsonUtil.toJson(payload.get("answers")));
        draft.setFlaggedJson(JsonUtil.toJson(payload.get("flaggedIds")));
        draft.setCurrentIndex(toInt(payload.get("currentIndex")) != null ? toInt(payload.get("currentIndex")) : 0);
        draft.setRemainingSeconds(toInt(payload.get("remainingSeconds")));
        examDraftDAO.upsert(draft);

        return ResponseEntity.ok(Map.of("success", true, "message", "Đã lưu tiến độ làm bài."));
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
        Optional<User> userOpt = userDAO.findById(uid);
        if (userOpt.isEmpty() || !userOpt.get().getIsActive()) {
            SessionAuthService.invalidateQuietly(session);
            return null;
        }
        return uid;
    }

    private boolean hasMismatchedUserId(Map<String, Object> payload, Integer authenticatedUserId) {
        if (payload == null || !payload.containsKey("userId") || payload.get("userId") == null) {
            return false;
        }
        Integer requested = toInt(payload.get("userId"));
        return requested == null || !requested.equals(authenticatedUserId);
    }

    private boolean belongsToExam(int examId, int questionId) {
        return questionDAO.getCAUHOI(examId).stream().anyMatch(q -> Objects.equals(q.getId(), questionId));
    }

    private String normalizeAttemptKey(String attemptKey, int examId) {
        if (attemptKey == null || attemptKey.isBlank()) {
            return "default_exam_" + examId;
        }
        String trimmed = attemptKey.trim();
        return trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
    }

    private String resolveAudioExtension(String originalName, String contentType) {
        if (originalName != null && originalName.contains(".")) {
            String ext = originalName.substring(originalName.lastIndexOf('.') + 1).trim().toLowerCase(Locale.ROOT);
            if (ALLOWED_AUDIO_EXTENSIONS.contains(ext)) {
                return ext;
            }
        }
        if (contentType.contains("webm")) return "webm";
        if (contentType.contains("ogg")) return "ogg";
        if (contentType.contains("mp4") || contentType.contains("m4a")) return "m4a";
        if (contentType.contains("wav")) return "wav";
        if (contentType.contains("mpeg") || contentType.contains("mp3")) return "mp3";
        return "webm";
    }

    public static int countWords(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }

    private Integer toInt(Object v) {
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Integer.parseInt(s.trim()); } catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("success", false, "message", message));
    }
}
