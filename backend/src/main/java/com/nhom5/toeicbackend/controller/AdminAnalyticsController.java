package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.service.AdminAnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST Controller Thống kê & Phân tích Học tập cho Quản trị viên (WP-7.1).
 * Bảo vệ bởi AdminInterceptor tại /api/admin/**.
 */
@RestController
@RequestMapping("/api/admin/analytics")
public class AdminAnalyticsController {

    private final AdminAnalyticsService adminAnalyticsService;

    public AdminAnalyticsController(AdminAnalyticsService adminAnalyticsService) {
        this.adminAnalyticsService = adminAnalyticsService;
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary(
            @RequestParam(value = "preset", required = false, defaultValue = "ALL") String preset,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "skill", required = false, defaultValue = "ALL") String skill) {
        AdminAnalyticsService.DateRangeFilter filter =
                adminAnalyticsService.resolveFilters(preset, startDate, endDate, skill);
        return ResponseEntity.ok(adminAnalyticsService.getFullAnalyticsSummary(filter));
    }

    @GetMapping("/questions")
    public ResponseEntity<Map<String, Object>> getQuestionAnalytics() {
        return ResponseEntity.ok(adminAnalyticsService.getQuestionAnalytics());
    }

    @GetMapping("/exams")
    public ResponseEntity<Map<String, Object>> getExamAnalytics(
            @RequestParam(value = "preset", required = false, defaultValue = "ALL") String preset,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "skill", required = false, defaultValue = "ALL") String skill) {
        AdminAnalyticsService.DateRangeFilter filter =
                adminAnalyticsService.resolveFilters(preset, startDate, endDate, skill);
        return ResponseEntity.ok(adminAnalyticsService.getExamActivityAnalytics(filter));
    }

    @GetMapping("/performance")
    public ResponseEntity<Map<String, Object>> getPerformanceAnalytics(
            @RequestParam(value = "preset", required = false, defaultValue = "ALL") String preset,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "skill", required = false, defaultValue = "ALL") String skill) {
        AdminAnalyticsService.DateRangeFilter filter =
                adminAnalyticsService.resolveFilters(preset, startDate, endDate, skill);
        return ResponseEntity.ok(adminAnalyticsService.getPerformanceAnalytics(filter));
    }

    @ExceptionHandler(AdminAnalyticsService.AnalyticsBadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(AdminAnalyticsService.AnalyticsBadRequestException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", ex.getMessage());
        return ResponseEntity.status(ex.getStatus()).body(body);
    }
}
