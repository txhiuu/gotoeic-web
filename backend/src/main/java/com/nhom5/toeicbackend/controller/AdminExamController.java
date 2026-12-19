package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.service.AdminExamService;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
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

/**
 * REST Controller Quản trị Đề thi, Cấu trúc Section, Composition câu hỏi & Trạng thái Công khai (WP-6.4).
 * Được bảo vệ bởi AdminInterceptor (/api/admin/**) và CsrfInterceptor (POST/PUT/PATCH/DELETE).
 */
@RestController
@RequestMapping("/api/admin/exams")
public class AdminExamController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final java.util.Set<String> VALID_SKILL_FILTERS = java.util.Set.of(
            "ALL", "LISTENING", "READING", "SPEAKING", "WRITING", "LR", "SW"
    );

    private final ExamDAO examDAO;
    private final AdminExamService adminExamService;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    public AdminExamController(ExamDAO examDAO, AdminExamService adminExamService) {
        this.examDAO = examDAO;
        this.adminExamService = adminExamService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listAdminExams(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "isPublic", required = false) String isPublicRaw,
            @RequestParam(value = "skill", required = false) String skillRaw) {

        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            return error(HttpStatus.BAD_REQUEST, "Tham số phân trang không hợp lệ (page >= 1, 1 <= size <= 100).");
        }

        Boolean isPublicFilter = null;
        if (isPublicRaw != null && !isPublicRaw.isBlank() && !"ALL".equalsIgnoreCase(isPublicRaw.trim())) {
            String v = isPublicRaw.trim().toLowerCase(Locale.ROOT);
            if ("true".equals(v)) {
                isPublicFilter = Boolean.TRUE;
            } else if ("false".equals(v)) {
                isPublicFilter = Boolean.FALSE;
            } else {
                return error(HttpStatus.BAD_REQUEST, "Trạng thái lọc isPublic không hợp lệ (ALL, true, false).");
            }
        }

        String normalizedSkill = null;
        if (skillRaw != null && !skillRaw.isBlank() && !"ALL".equalsIgnoreCase(skillRaw.trim())) {
            normalizedSkill = skillRaw.trim().toUpperCase(Locale.ROOT);
            if (!VALID_SKILL_FILTERS.contains(normalizedSkill)) {
                return error(HttpStatus.BAD_REQUEST, "Kỹ năng lọc đề thi không hợp lệ.");
            }
        }

        long totalItems = examDAO.countAdminExams(search, isPublicFilter, normalizedSkill);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / size));
        long offset = (long) (page - 1) * size;
        List<Map<String, Object>> items = (offset >= totalItems || totalItems == 0)
                ? List.of()
                : examDAO.findAdminExamsPaged(search, isPublicFilter, normalizedSkill, size, (int) offset);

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
    public ResponseEntity<Map<String, Object>> getAdminExamDetail(@PathVariable("id") int id) {
        return ResponseEntity.ok(adminExamService.getAdminExamDetail(id));
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<Map<String, Object>> getSafeExamPreview(@PathVariable("id") int id) {
        return ResponseEntity.ok(adminExamService.getSafeExamPreview(id));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createExam(
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {
        Integer sessionUserId = resolveSessionUserId(request);
        try {
            Map<String, Object> created = adminExamService.createExam(payload, sessionUserId);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", "Tạo đề thi nháp thành công.");
            body.put("exam", created);
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        } catch (DataIntegrityViolationException ex) {
            return error(HttpStatus.CONFLICT, "Mã đề thi hoặc dữ liệu tham chiếu đã tồn tại.");
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateExamMetadata(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        try {
            Map<String, Object> updated = adminExamService.updateExamMetadata(id, payload);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", "Cập nhật thông tin đề thi thành công.");
            body.put("exam", updated);
            return ResponseEntity.ok(body);
        } catch (DataIntegrityViolationException ex) {
            return error(HttpStatus.CONFLICT, "Mã đề thi đã được sử dụng bởi đề thi khác.");
        }
    }

    @PatchMapping("/{id}/visibility")
    public ResponseEntity<Map<String, Object>> updateVisibility(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null || !(payload.get("isPublic") instanceof Boolean nextPublic)) {
            return error(HttpStatus.BAD_REQUEST, "Trường isPublic (true/false) là bắt buộc.");
        }
        Map<String, Object> updated = adminExamService.updateVisibility(id, nextPublic);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", nextPublic ? "Đã công khai đề thi cho học viên." : "Đã chuyển đề thi về trạng thái ẩn (bản nháp).");
        body.put("exam", updated);
        return ResponseEntity.ok(body);
    }

    @PutMapping("/{id}/sections")
    public ResponseEntity<Map<String, Object>> updateExamSections(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("sections")) {
            return error(HttpStatus.BAD_REQUEST, "Vui lòng gửi trường sections.");
        }
        Map<String, Object> updated = adminExamService.replaceSections(id, payload.get("sections"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", "Cập nhật cấu trúc phần thi thành công.");
        body.put("exam", updated);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/{id}/questions")
    public ResponseEntity<Map<String, Object>> addQuestionsToExam(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu thêm câu hỏi không được để trống.");
        }
        List<Integer> qIds;
        if (payload.containsKey("questionIds")) {
            qIds = adminExamService.parseQuestionIds(payload.get("questionIds"));
        } else if (payload.containsKey("questionId")) {
            qIds = adminExamService.parseQuestionIds(List.of(payload.get("questionId")));
        } else {
            return error(HttpStatus.BAD_REQUEST, "Vui lòng cung cấp questionIds hoặc questionId.");
        }
        Map<String, Object> updated = adminExamService.addQuestionsToExam(id, qIds);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", "Đã thêm " + qIds.size() + " câu hỏi vào đề thi.");
        body.put("exam", updated);
        return ResponseEntity.ok(body);
    }

    @DeleteMapping("/{id}/questions/{questionId}")
    public ResponseEntity<Map<String, Object>> removeQuestionFromExam(
            @PathVariable("id") int id,
            @PathVariable("questionId") int questionId) {
        Map<String, Object> updated = adminExamService.removeQuestionFromExam(id, questionId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", "Đã gỡ câu hỏi khỏi đề thi và cập nhật thứ tự.");
        body.put("exam", updated);
        return ResponseEntity.ok(body);
    }

    @PutMapping({"/{id}/questions/order", "/{id}/composition"})
    public ResponseEntity<Map<String, Object>> replaceCompositionOrOrder(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("questionIds")) {
            return error(HttpStatus.BAD_REQUEST, "Vui lòng cung cấp danh sách questionIds theo thứ tự.");
        }
        List<Integer> orderedIds = adminExamService.parseQuestionIds(payload.get("questionIds"));
        Map<String, Object> updated = adminExamService.replaceComposition(id, orderedIds);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", "Đã lưu danh sách và thứ tự câu hỏi cho đề thi.");
        body.put("exam", updated);
        return ResponseEntity.ok(body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteExam(@PathVariable("id") int id) {
        adminExamService.deleteExamSafely(id);
        return ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa đề thi nháp thành công (ngân hàng câu hỏi được giữ nguyên)."));
    }

    @ExceptionHandler(AdminExamService.ApiValidationException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(AdminExamService.ApiValidationException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch() {
        return error(HttpStatus.BAD_REQUEST, "Tham số ID đề thi không hợp lệ.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidJson() {
        return error(HttpStatus.BAD_REQUEST, "Dữ liệu JSON đề thi không hợp lệ.");
    }

    private Integer resolveSessionUserId(HttpServletRequest request) {
        if (sessionAuthService != null) {
            return sessionAuthService.resolveActiveSessionUserId(request);
        }
        HttpSession session = request != null ? request.getSession(false) : null;
        Object val = session != null ? session.getAttribute(AuthSessionHelper.ATTR_USER_ID) : null;
        return val instanceof Integer id ? id : null;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
