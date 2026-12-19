package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.service.AdminAnalyticsService;
import com.nhom5.toeicbackend.service.AdminExcelImportService;
import com.nhom5.toeicbackend.service.AdminExportService;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST Controller WP-7.2 & WP-7.3: Import Excel (.xlsx) có Preview/Validation giao dịch an toàn,
 * Tải Template và Export Questions/Exams/Analytics (.xlsx / .csv).
 * Được bảo vệ bởi AdminInterceptor (/api/admin/**) và CsrfInterceptor (POST).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminImportExportController {

    private final AdminExcelImportService importService;
    private final AdminExportService exportService;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    public AdminImportExportController(AdminExcelImportService importService, AdminExportService exportService) {
        this.importService = importService;
        this.exportService = exportService;
    }

    // ==================== WP-7.2 IMPORT WORKFLOW ====================

    @GetMapping("/import-export/template")
    public ResponseEntity<byte[]> downloadImportTemplate() throws IOException {
        byte[] bytes = importService.generateTemplateWorkbook();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"GoToeic_Question_Import_Template.xlsx\"")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(bytes);
    }

    @PostMapping(value = "/import-export/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> validateImport(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "duplicatePolicy", required = false, defaultValue = "REJECT") String duplicatePolicy,
            HttpServletRequest request) {
        Integer adminId = resolveSessionUserId(request);
        return ResponseEntity.ok(importService.validateAndPreview(file, duplicatePolicy, adminId));
    }

    @PostMapping("/import-export/confirm")
    public ResponseEntity<Map<String, Object>> confirmImport(
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {
        if (payload == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu xác nhận import không được trống.");
        }
        String batchToken = payload.get("batchToken") != null ? String.valueOf(payload.get("batchToken")) : null;
        Integer adminId = resolveSessionUserId(request);
        return ResponseEntity.ok(importService.confirmImport(batchToken, adminId));
    }

    // ==================== WP-7.3 EXPORT ====================

    @GetMapping("/export/questions")
    public ResponseEntity<byte[]> exportQuestions(
            @RequestParam(value = "format", required = false, defaultValue = "xlsx") String format,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "skill", required = false) String skill,
            @RequestParam(value = "part", required = false) String part,
            @RequestParam(value = "topicId", required = false) Integer topicId,
            @RequestParam(value = "levelId", required = false) Integer levelId,
            @RequestParam(value = "questionType", required = false) String questionType) throws IOException {
        AdminExportService.ExportPayload file = exportService.exportQuestions(
                format, search, skill, part, topicId, levelId, questionType);
        return toFileResponse(file);
    }

    @GetMapping("/export/exams")
    public ResponseEntity<byte[]> exportExams(
            @RequestParam(value = "format", required = false, defaultValue = "xlsx") String format,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "isPublic", required = false) String isPublic,
            @RequestParam(value = "skill", required = false) String skill) throws IOException {
        AdminExportService.ExportPayload file = exportService.exportExams(format, search, isPublic, skill);
        return toFileResponse(file);
    }

    @GetMapping("/export/analytics")
    public ResponseEntity<byte[]> exportAnalytics(
            @RequestParam(value = "format", required = false, defaultValue = "xlsx") String format,
            @RequestParam(value = "preset", required = false, defaultValue = "ALL") String preset,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "skill", required = false, defaultValue = "ALL") String skill) throws IOException {
        AdminExportService.ExportPayload file = exportService.exportAnalytics(format, preset, startDate, endDate, skill);
        return toFileResponse(file);
    }

    // ==================== EXCEPTION HANDLERS ====================

    @ExceptionHandler(AdminExcelImportService.ImportException.class)
    public ResponseEntity<Map<String, Object>> handleImportError(AdminExcelImportService.ImportException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("canConfirm", false);
        body.put("message", ex.getMessage());
        if (ex.getErrors() != null && !ex.getErrors().isEmpty()) {
            body.put("errors", ex.getErrors());
        }
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    @ExceptionHandler(AdminExportService.ExportBadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleExportError(AdminExportService.ExportBadRequestException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(AdminAnalyticsService.AnalyticsBadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleAnalyticsError(AdminAnalyticsService.AnalyticsBadRequestException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    private ResponseEntity<byte[]> toFileResponse(AdminExportService.ExportPayload payload) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.filename() + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(payload.bytes());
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
