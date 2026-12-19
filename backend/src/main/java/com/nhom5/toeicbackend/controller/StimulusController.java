package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dao.MediaAssetDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.dto.JsonUtil;
import com.nhom5.toeicbackend.model.Part;
import com.nhom5.toeicbackend.model.Stimulus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * REST Controller Quản lý Stimulus (đoạn văn, hội thoại, bảng biểu dùng chung) - WP-6.3.
 * Được bảo vệ bởi AdminInterceptor (/api/admin/**) và CsrfInterceptor.
 */
@RestController
@RequestMapping("/api/admin/stimuli")
public class StimulusController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> VALID_SKILLS = Set.of("LISTENING", "READING", "SPEAKING", "WRITING");

    private final StimulusDAO stimulusDAO;
    private final PartDAO partDAO;
    private final MediaAssetDAO mediaAssetDAO;

    public StimulusController(StimulusDAO stimulusDAO, PartDAO partDAO, MediaAssetDAO mediaAssetDAO) {
        this.stimulusDAO = stimulusDAO;
        this.partDAO = partDAO;
        this.mediaAssetDAO = mediaAssetDAO;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listStimuli(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "skill", required = false) String skill,
            @RequestParam(value = "partId", required = false) Integer partId,
            @RequestParam(value = "stimulusType", required = false) String stimulusType) {

        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            return error(HttpStatus.BAD_REQUEST, "Tham số phân trang không hợp lệ (page >= 1, 1 <= size <= 100).");
        }
        String normalizedSkill = null;
        if (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill.trim())) {
            normalizedSkill = skill.trim().toUpperCase(Locale.ROOT);
            if (!VALID_SKILLS.contains(normalizedSkill)) {
                return error(HttpStatus.BAD_REQUEST, "Kỹ năng lọc Stimulus không hợp lệ.");
            }
        }

        long totalItems = stimulusDAO.countAdminStimuli(search, normalizedSkill, partId, stimulusType);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / size));
        long offset = (long) (page - 1) * size;
        List<Map<String, Object>> items = (offset >= totalItems || totalItems == 0)
                ? List.of()
                : stimulusDAO.findAdminStimuli(search, normalizedSkill, partId, stimulusType, size, (int) offset);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("items", items);
        body.put("page", page);
        body.put("size", size);
        body.put("totalItems", totalItems);
        body.put("totalPages", totalPages);
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(totalItems))
                .body(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getStimulusDetail(@PathVariable("id") int id) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID Stimulus không hợp lệ.");
        }
        Optional<Stimulus> opt = stimulusDAO.findById(id);
        if (opt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy Stimulus có id = " + id);
        }
        Stimulus s = opt.get();
        List<Map<String, Object>> linkedQuestions = stimulusDAO.findLinkedQuestions(id);

        Map<String, Object> item = toAdminStimulusMap(s, linkedQuestions.size());
        item.put("linkedQuestions", linkedQuestions);

        return ResponseEntity.ok(Map.of("success", true, "item", item));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createStimulus(
            @RequestBody(required = false) Map<String, Object> payload) {
        Stimulus target = new Stimulus();
        String validationError = validateAndPopulateStimulus(target, payload, null);
        if (validationError != null) {
            return error(HttpStatus.BAD_REQUEST, validationError);
        }
        if (stimulusDAO.findByCode(target.getStimulusCode()).isPresent()) {
            return error(HttpStatus.CONFLICT, "Mã Stimulus \"" + target.getStimulusCode() + "\" đã tồn tại.");
        }
        try {
            Stimulus saved = stimulusDAO.save(target);
            Stimulus full = saved.getId() != null ? stimulusDAO.findById(saved.getId()).orElse(saved) : saved;
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("success", true, "message", "Tạo Stimulus thành công.", "item", toAdminStimulusMap(full, 0)));
        } catch (DataIntegrityViolationException ex) {
            return error(HttpStatus.CONFLICT, "Mã Stimulus đã tồn tại hoặc tham chiếu không hợp lệ.");
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateStimulus(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID Stimulus không hợp lệ.");
        }
        Optional<Stimulus> existingOpt = stimulusDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy Stimulus có id = " + id);
        }
        Stimulus existing = existingOpt.get();
        Stimulus target = new Stimulus();
        target.setId(id);
        String validationError = validateAndPopulateStimulus(target, payload, existing);
        if (validationError != null) {
            return error(HttpStatus.BAD_REQUEST, validationError);
        }
        Optional<Stimulus> dup = stimulusDAO.findByCode(target.getStimulusCode());
        if (dup.isPresent() && !dup.get().getId().equals(id)) {
            return error(HttpStatus.CONFLICT, "Mã Stimulus \"" + target.getStimulusCode() + "\" đã được sử dụng.");
        }
        stimulusDAO.update(target);
        Stimulus refreshed = stimulusDAO.findById(id).orElse(target);
        int linkedCount = stimulusDAO.findLinkedQuestions(id).size();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Cập nhật Stimulus thành công.",
                "item", toAdminStimulusMap(refreshed, linkedCount)
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteStimulus(@PathVariable("id") int id) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID Stimulus không hợp lệ.");
        }
        if (stimulusDAO.findById(id).isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy Stimulus có id = " + id);
        }
        if (stimulusDAO.hasLinkedQuestions(id)) {
            return error(HttpStatus.CONFLICT,
                    "Không thể xóa Stimulus đang được gắn với câu hỏi. Vui lòng gỡ liên kết câu hỏi trước.");
        }
        int rows = stimulusDAO.deleteById(id);
        return rows > 0
                ? ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa Stimulus thành công."))
                : error(HttpStatus.INTERNAL_SERVER_ERROR, "Xóa Stimulus thất bại.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch() {
        return error(HttpStatus.BAD_REQUEST, "Tham số Stimulus không hợp lệ.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidJson() {
        return error(HttpStatus.BAD_REQUEST, "Dữ liệu JSON Stimulus không hợp lệ.");
    }

    private String validateAndPopulateStimulus(Stimulus target, Map<String, Object> body, Stimulus existing) {
        if (body == null) {
            return "Dữ liệu Stimulus không được để trống.";
        }

        String code = body.containsKey("stimulusCode")
                ? trimToNull(body.get("stimulusCode"))
                : (existing != null ? existing.getStimulusCode() : null);
        if (code == null) {
            return "Mã Stimulus (stimulusCode) không được để trống.";
        }
        if (code.length() > 100) {
            return "Mã Stimulus tối đa 100 ký tự.";
        }

        Integer partId = existing != null ? existing.getPartId() : null;
        if (body.containsKey("partId")) {
            Object rawPartId = body.get("partId");
            if (rawPartId == null || String.valueOf(rawPartId).isBlank()) {
                partId = null;
            } else {
                partId = parsePositiveInt(rawPartId);
                if (partId == null) {
                    return "partId không hợp lệ.";
                }
            }
        } else if (body.containsKey("partCode")) {
            String partCode = trimToNull(body.get("partCode"));
            if (partCode == null) {
                partId = null;
            } else {
                Optional<Part> byCode = partDAO.findByCode(partCode);
                if (byCode.isEmpty()) {
                    return "Không tìm thấy Part TOEIC: " + partCode;
                }
                partId = byCode.get().getId();
            }
        }

        Part resolvedPart = null;
        if (partId != null) {
            Optional<Part> pOpt = partDAO.findById(partId);
            if (pOpt.isEmpty()) {
                return "Part TOEIC có id = " + partId + " không tồn tại.";
            }
            resolvedPart = pOpt.get();
        }

        String skillRaw = body.containsKey("skill")
                ? trimToNull(body.get("skill"))
                : (existing != null ? existing.getSkill() : (resolvedPart != null ? resolvedPart.getSkill() : null));
        if (skillRaw == null && resolvedPart != null) {
            skillRaw = resolvedPart.getSkill();
        }
        if (skillRaw == null) {
            return "Kỹ năng (skill) của Stimulus không được để trống.";
        }
        String skill = skillRaw.toUpperCase(Locale.ROOT);
        if (!VALID_SKILLS.contains(skill)) {
            return "Kỹ năng không hợp lệ (LISTENING, READING, SPEAKING, WRITING).";
        }
        if (resolvedPart != null && !resolvedPart.getSkill().equalsIgnoreCase(skill)) {
            return "Part " + resolvedPart.getCode() + " thuộc kỹ năng " + resolvedPart.getSkill()
                    + ", không khớp với kỹ năng " + skill + ".";
        }

        String stimulusType = body.containsKey("stimulusType")
                ? trimToNull(body.get("stimulusType"))
                : (existing != null ? existing.getStimulusType() : "PASSAGE");
        if (stimulusType == null) {
            stimulusType = "LISTENING".equals(skill) ? "AUDIO_GROUP" : "PASSAGE";
        }
        if (stimulusType.length() > 40) {
            return "Loại Stimulus (stimulusType) tối đa 40 ký tự.";
        }

        String title = body.containsKey("title") ? trimToNull(body.get("title")) : (existing != null ? existing.getTitle() : null);
        if (title != null && title.length() > 255) {
            return "Tiêu đề Stimulus tối đa 255 ký tự.";
        }

        String contentText = body.containsKey("contentText")
                ? trimToNull(body.get("contentText"))
                : (existing != null ? existing.getContentText() : null);
        String translationVi = body.containsKey("translationVi")
                ? trimToNull(body.get("translationVi"))
                : (existing != null ? existing.getTranslationVi() : null);
        String transcriptEn = body.containsKey("transcriptEn")
                ? trimToNull(body.get("transcriptEn"))
                : (existing != null ? existing.getTranscriptEn() : null);
        String transcriptVi = body.containsKey("transcriptVi")
                ? trimToNull(body.get("transcriptVi"))
                : (existing != null ? existing.getTranscriptVi() : null);

        String audioUrl = body.containsKey("audioUrl")
                ? trimToNull(body.get("audioUrl"))
                : (existing != null ? existing.getAudioUrl() : null);
        if (!isSafeMediaUrl(audioUrl)) {
            return "Đường dẫn audioUrl không hợp lệ.";
        }
        String imageUrl = body.containsKey("imageUrl")
                ? trimToNull(body.get("imageUrl"))
                : (existing != null ? existing.getImageUrl() : null);
        if (!isSafeMediaUrl(imageUrl)) {
            return "Đường dẫn imageUrl không hợp lệ.";
        }

        String documentsJson = existing != null ? existing.getDocumentsJson() : null;
        if (body.containsKey("documentsJson")) {
            documentsJson = trimToNull(body.get("documentsJson"));
            if (documentsJson != null && JsonUtil.parseListOfObjectsOrEmpty(documentsJson).isEmpty()
                    && !"[]".equals(documentsJson)) {
                return "documentsJson phải là chuỗi JSON mảng hợp lệ.";
            }
        }

        Integer mediaAssetId = existing != null ? existing.getMediaAssetId() : null;
        if (body.containsKey("mediaAssetId")) {
            Object rawMid = body.get("mediaAssetId");
            if (rawMid == null || String.valueOf(rawMid).isBlank()) {
                mediaAssetId = null;
            } else {
                mediaAssetId = parsePositiveInt(rawMid);
                if (mediaAssetId == null || mediaAssetDAO.findById(mediaAssetId).isEmpty()) {
                    return "Tài nguyên media (mediaAssetId) không tồn tại.";
                }
            }
        }

        target.setStimulusCode(code);
        target.setPartId(partId);
        target.setPartCode(resolvedPart != null ? resolvedPart.getCode() : null);
        target.setSkill(skill);
        target.setStimulusType(stimulusType.toUpperCase(Locale.ROOT));
        target.setTitle(title);
        target.setContentText(contentText);
        target.setDocumentsJson(documentsJson);
        target.setTranslationVi(translationVi);
        target.setAudioUrl(audioUrl);
        target.setImageUrl(imageUrl);
        target.setTranscriptEn(transcriptEn);
        target.setTranscriptVi(transcriptVi);
        target.setMediaAssetId(mediaAssetId);
        return null;
    }

    private Map<String, Object> toAdminStimulusMap(Stimulus s, int questionCount) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", s.getId());
        map.put("stimulusCode", s.getStimulusCode());
        map.put("partId", s.getPartId());
        map.put("partCode", s.getPartCode());
        map.put("skill", s.getSkill());
        map.put("stimulusType", s.getStimulusType());
        map.put("title", s.getTitle());
        map.put("contentText", s.getContentText());
        map.put("documentsJson", s.getDocumentsJson());
        map.put("translationVi", s.getTranslationVi());
        map.put("audioUrl", s.getAudioUrl());
        map.put("imageUrl", s.getImageUrl());
        map.put("transcriptEn", s.getTranscriptEn());
        map.put("transcriptVi", s.getTranscriptVi());
        map.put("mediaAssetId", s.getMediaAssetId());
        map.put("createdAt", s.getCreatedAt());
        map.put("questionCount", questionCount);
        return map;
    }

    private boolean isSafeMediaUrl(String url) {
        if (url == null) {
            return true;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (url.contains("..") || lower.startsWith("javascript:") || lower.startsWith("data:")) {
            return false;
        }
        return url.startsWith("/") || lower.startsWith("http://") || lower.startsWith("https://");
    }

    private Integer parsePositiveInt(Object val) {
        try {
            int n = Integer.parseInt(String.valueOf(val).trim());
            return n > 0 ? n : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String trimToNull(Object val) {
        if (val == null) return null;
        String trimmed = String.valueOf(val).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
