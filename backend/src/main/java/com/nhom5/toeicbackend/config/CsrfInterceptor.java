package com.nhom5.toeicbackend.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Locale;
import java.util.Set;

/**
 * Bảo vệ các endpoint thay đổi trạng thái (/api/** với POST/PUT/PATCH/DELETE)
 * bằng Synchronizer Token Pattern tương thích HttpSession.
 * Chạy ở tầng Servlet Filter trước DispatcherServlet để chặn ngay cả request PATCH/route chưa ánh xạ
 * nếu thiếu hoặc sai X-CSRF-TOKEN, so sánh bằng MessageDigest.isEqual, không ghi log token và không đọc từ URL.
 */
public class CsrfInterceptor implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        return validateRequest(request, response);
    }

    public static boolean validateRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
        if (!DispatcherType.REQUEST.equals(request.getDispatcherType())) {
            return true;
        }

        String method = request.getMethod();
        if (method != null && SAFE_METHODS.contains(method.toUpperCase(Locale.ROOT))) {
            return true;
        }

        String uri = request.getRequestURI();
        if (uri != null && (uri.contains("..") || uri.contains(";"))) {
            writeCsrfForbidden(response, true);
            return false;
        }

        HttpSession session = request.getSession(false);
        String headerToken = request.getHeader(AuthSessionHelper.CSRF_HEADER_NAME);
        if (!AuthSessionHelper.isValidCsrfToken(session, headerToken)) {
            boolean missingSession = session == null || AuthSessionHelper.getSessionCsrfToken(session) == null;
            writeCsrfForbidden(response, missingSession);
            return false;
        }

        return true;
    }

    private static void writeCsrfForbidden(HttpServletResponse response, boolean missingSession) throws Exception {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        String message = missingSession
                ? "Phiên làm việc đã hết hạn hoặc thiếu mã bảo mật CSRF. Vui lòng tải lại và thử lại."
                : "Mã bảo mật CSRF không hợp lệ. Vui lòng thử lại.";
        response.getWriter().write(
                "{\"success\": false, \"csrfError\": true, \"message\": \"" + message + "\"}"
        );
    }
}
