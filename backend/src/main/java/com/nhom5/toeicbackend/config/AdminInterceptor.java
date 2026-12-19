package com.nhom5.toeicbackend.config;

import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

public class AdminInterceptor implements HandlerInterceptor {

    private final SessionAuthService sessionAuthService;

    public AdminInterceptor() {
        this.sessionAuthService = null;
    }

    public AdminInterceptor(SessionAuthService sessionAuthService) {
        this.sessionAuthService = sessionAuthService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 1. Cho phép request OPTIONS (Preflight) đi qua để trình duyệt kiểm tra CORS
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = resolveNormalizedPath(request);
        if (path.contains("..") || path.contains(";")) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền truy cập API quản trị này!");
            return false;
        }

        // 2. Cho phép đọc (GET) danh sách/chi tiết câu hỏi và đề thi công khai (đã ẩn correctAnswer cho non-ADMIN)
        boolean isPublicQuestionOrExamRead = "GET".equalsIgnoreCase(request.getMethod())
                && (path.equals("/api/questions")
                || path.startsWith("/api/questions/")
                || path.equals("/api/exams")
                || path.startsWith("/api/exams/"));
        if (isPublicQuestionOrExamRead) {
            return true;
        }

        // 3. Kiểm tra trạng thái & quyền ADMIN trực tiếp từ DB qua SessionAuthService (chống stale session khi khóa/hạ quyền)
        if (sessionAuthService == null) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền truy cập API quản trị này!");
            return false;
        }

        SessionAuthService.SessionValidation validation = sessionAuthService.validateSession(request);
        if (validation.status() == SessionAuthService.Status.INACTIVE_OR_MISSING) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Phiên đăng nhập không hợp lệ hoặc tài khoản đã bị khóa.");
            return false;
        }
        if (validation.status() == SessionAuthService.Status.ROLE_CHANGED) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Quyền tài khoản đã thay đổi, phiên cũ đã bị thu hồi. Vui lòng đăng nhập lại.");
            return false;
        }
        if (!validation.isActiveAdmin()) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền truy cập API quản trị này!");
            return false;
        }
        return true;
    }

    private String resolveNormalizedPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        return uri;
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws Exception {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"success\": false, \"message\": \"" + message + "\", \"error\": \"" + message + "\"}"
        );
    }
}
