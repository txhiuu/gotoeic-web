package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.DangNhapService;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private DangNhapService dangNhapService;

    @Autowired(required = false)
    private UserDAO userDAO;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @Value("${app.auth.frontend-base-url:}")
    private String configuredFrontendBaseUrl;

    @GetMapping("/csrf")
    public ResponseEntity<?> csrf(HttpServletRequest request) {
        String token = AuthSessionHelper.ensureCsrfToken(request);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of(
                        "success", true,
                        "csrfToken", token,
                        "headerName", AuthSessionHelper.CSRF_HEADER_NAME
                ));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody(required = false) Map<String, String> request, HttpServletRequest httpRequest) {
        String email = request != null ? request.get("email") : null;
        String password = request == null ? null
                : (request.get("password") != null ? request.get("password") : request.get("matKhau"));

        Map<String, Object> result = dangNhapService.kiemTraDangNhap(email, password);
        boolean success = Boolean.TRUE.equals(result.get("success"));

        if (success) {
            AuthSessionHelper.bindAuthenticatedSession(httpRequest, result, email);
            return ResponseEntity.ok(result);
        }
        if (Boolean.TRUE.equals(result.get("locked"))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(result);
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(result);
    }

    // Kiểm tra trạng thái phiên đăng nhập hiện tại
    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        if (sessionAuthService != null) {
            SessionAuthService.SessionValidation validation = sessionAuthService.validateSession(request);
            if (!validation.isAuthenticated()) {
                String msg = switch (validation.status()) {
                    case INACTIVE_OR_MISSING -> "Phiên đăng nhập không còn hợp lệ hoặc tài khoản đã bị khóa";
                    case ROLE_CHANGED -> "Quyền tài khoản đã thay đổi, vui lòng đăng nhập lại";
                    default -> "Chưa đăng nhập";
                };
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                        "authenticated", false,
                        "message", msg
                ));
            }
            User current = validation.user();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("role", current.getRole());
            body.put("email", current.getEmail());
            body.put("userId", current.getId());
            body.put("fullName", current.getFullName());
            body.put("createdAt", current.getCreatedAt());
            return ResponseEntity.ok(body);
        }

        HttpSession session = request.getSession(false);
        Object roleObj = session != null ? session.getAttribute(AuthSessionHelper.ATTR_USER_ROLE) : null;
        Object userIdObj = session != null ? session.getAttribute(AuthSessionHelper.ATTR_USER_ID) : null;
        if (roleObj == null || userIdObj == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "authenticated", false,
                    "message", "Chưa đăng nhập"
            ));
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("authenticated", true);
        body.put("role", roleObj);
        body.put("email", session.getAttribute(AuthSessionHelper.ATTR_USER_EMAIL));
        body.put("userId", userIdObj);
        if (session.getAttribute(AuthSessionHelper.ATTR_USER_NAME) != null) {
            body.put("fullName", session.getAttribute(AuthSessionHelper.ATTR_USER_NAME));
        }
        return ResponseEntity.ok(body);
    }

    // Đăng xuất và vô hiệu hóa session + CSRF token + cookie
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(AuthSessionHelper.ATTR_CSRF_TOKEN);
            session.invalidate();
        }
        ResponseCookie expiredCookie = ResponseCookie.from("JSESSIONID", "")
                .path("/")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(0)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredCookie.toString())
                .body(Map.of("success", true, "message", "Đăng xuất thành công"));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody(required = false) Map<String, String> request) {
        String email = request != null ? request.get("email") : null;
        String password = request == null ? null
                : (request.get("password") != null ? request.get("password") : request.get("matKhau"));
        String fullName = request == null ? null
                : (request.get("fullName") != null ? request.get("fullName") : request.get("full_name"));

        Map<String, Object> result = dangNhapService.dangKy(email, password, fullName);
        boolean success = Boolean.TRUE.equals(result.get("success"));

        if (success) {
            return ResponseEntity.ok(result);
        }
        return ResponseEntity.badRequest().body(result);
    }

    @GetMapping("/profile")
    public ResponseEntity<?> getProfile(
            @RequestParam(value = "userId", required = false) Integer requestedUserId,
            HttpServletRequest request) {
        Integer userId = resolveActiveSessionUserId(request);
        if (userId == null) {
            return unauthorizedResponse("Vui lòng đăng nhập để xem hồ sơ cá nhân.");
        }
        if (requestedUserId != null && !requestedUserId.equals(userId)) {
            return forbiddenResponse("Bạn chỉ có thể xem hồ sơ của tài khoản mình.");
        }
        Map<String, Object> result = dangNhapService.getProfile(userId);
        if (Boolean.TRUE.equals(result.get("inactiveOrMissing"))) {
            invalidateQuietly(request);
            return unauthorizedResponse((String) result.get("message"));
        }
        return Boolean.TRUE.equals(result.get("success"))
                ? ResponseEntity.ok(result)
                : ResponseEntity.badRequest().body(result);
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        Integer userId = resolveActiveSessionUserId(request);
        if (userId == null) {
            return unauthorizedResponse("Vui lòng đăng nhập để cập nhật hồ sơ cá nhân.");
        }
        if (hasMismatchedTargetUserId(body, userId)) {
            return forbiddenResponse("Không thể cập nhật hồ sơ của tài khoản khác.");
        }

        String fullName = extractString(body, "fullName");
        if (fullName == null) {
            fullName = extractString(body, "full_name");
        }
        Map<String, Object> result = dangNhapService.updateProfile(userId, fullName);
        if (Boolean.TRUE.equals(result.get("inactiveOrMissing"))) {
            invalidateQuietly(request);
            return unauthorizedResponse((String) result.get("message"));
        }
        if (Boolean.TRUE.equals(result.get("success"))) {
            HttpSession session = request.getSession(false);
            Object userObj = result.get("user");
            if (session != null && userObj instanceof Map<?, ?> userMap && userMap.get("fullName") != null) {
                session.setAttribute(AuthSessionHelper.ATTR_USER_NAME, String.valueOf(userMap.get("fullName")));
            }
            return ResponseEntity.ok(result);
        }
        return ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        Integer userId = resolveActiveSessionUserId(request);
        if (userId == null) {
            return unauthorizedResponse("Vui lòng đăng nhập để đổi mật khẩu.");
        }
        if (hasMismatchedTargetUserId(body, userId)) {
            return forbiddenResponse("Không thể đổi mật khẩu cho tài khoản khác.");
        }

        String currentPassword = extractString(body, "currentPassword");
        String newPassword = extractString(body, "newPassword");
        String confirmPassword = extractString(body, "confirmPassword");

        Map<String, Object> result = dangNhapService.changePassword(userId, currentPassword, newPassword, confirmPassword);
        if (Boolean.TRUE.equals(result.get("inactiveOrMissing"))) {
            invalidateQuietly(request);
            return unauthorizedResponse((String) result.get("message"));
        }
        if (Boolean.TRUE.equals(result.get("success"))) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                request.changeSessionId();
                AuthSessionHelper.rotateCsrfToken(session);
            }
            return ResponseEntity.ok(result);
        }
        return ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request) {
        String email = body != null ? body.get("email") : null;
        String baseUrl = resolveSafeBaseUrl(request);
        Map<String, Object> result = dangNhapService.requestPasswordReset(email, baseUrl);
        if (Boolean.TRUE.equals(result.get("rateLimited"))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(result);
        }
        if (Boolean.TRUE.equals(result.get("serviceUnavailable"))) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
        }
        return Boolean.TRUE.equals(result.get("success"))
                ? ResponseEntity.ok(result)
                : ResponseEntity.badRequest().body(result);
    }

    @GetMapping("/reset-password/validate")
    public ResponseEntity<?> validateResetToken(@RequestParam(value = "token", required = false) String token) {
        Map<String, Object> result = dangNhapService.validateResetToken(token);
        return Boolean.TRUE.equals(result.get("valid"))
                ? ResponseEntity.ok(result)
                : ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody(required = false) Map<String, String> body) {
        String token = body != null ? body.get("token") : null;
        String newPassword = body != null ? body.get("newPassword") : null;
        String confirmPassword = body != null ? body.get("confirmPassword") : null;
        Map<String, Object> result = dangNhapService.resetPassword(token, newPassword, confirmPassword);
        return Boolean.TRUE.equals(result.get("success"))
                ? ResponseEntity.ok(result)
                : ResponseEntity.badRequest().body(result);
    }

    private Integer resolveActiveSessionUserId(HttpServletRequest request) {
        if (sessionAuthService != null) {
            return sessionAuthService.resolveActiveSessionUserId(request);
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object userIdObj = session.getAttribute(AuthSessionHelper.ATTR_USER_ID);
        Object roleObj = session.getAttribute(AuthSessionHelper.ATTR_USER_ROLE);
        if (!(userIdObj instanceof Integer userId) || roleObj == null) {
            return null;
        }
        if (userDAO != null) {
            Optional<User> currentOpt = userDAO.findById(userId);
            if (currentOpt.isEmpty() || !currentOpt.get().getIsActive()) {
                session.invalidate();
                return null;
            }
        }
        return userId;
    }

    private boolean hasMismatchedTargetUserId(Map<String, Object> body, Integer authenticatedUserId) {
        if (body == null || authenticatedUserId == null) {
            return false;
        }
        Object rawTarget = body.containsKey("userId") ? body.get("userId") : body.get("id");
        if (rawTarget == null) {
            return false;
        }
        Integer parsed = null;
        if (rawTarget instanceof Integer i) {
            parsed = i;
        } else if (rawTarget instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
            parsed = l.intValue();
        } else if (rawTarget instanceof String s && !s.isBlank()) {
            try {
                parsed = Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return true;
            }
        } else {
            return true;
        }
        return !authenticatedUserId.equals(parsed);
    }

    private String extractString(Map<String, Object> body, String key) {
        if (body == null || body.get(key) == null) {
            return null;
        }
        return String.valueOf(body.get(key));
    }

    private ResponseEntity<Map<String, Object>> forbiddenResponse(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "success", false,
                "message", message
        ));
    }

    private void invalidateQuietly(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private ResponseEntity<Map<String, Object>> unauthorizedResponse(String message) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "authenticated", false,
                "success", false,
                "message", message
        ));
    }

    private String resolveSafeBaseUrl(HttpServletRequest request) {
        if (configuredFrontendBaseUrl != null && !configuredFrontendBaseUrl.isBlank()) {
            return configuredFrontendBaseUrl.trim().replaceAll("/+$", "");
        }
        if (request == null) {
            return "";
        }
        String scheme = "https".equalsIgnoreCase(request.getScheme()) ? "https" : "http";
        String host = request.getServerName() != null ? request.getServerName().replaceAll("[^a-zA-Z0-9.-]", "") : "localhost";
        int port = request.getServerPort();
        boolean isDefaultPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        return isDefaultPort ? (scheme + "://" + host) : (scheme + "://" + host + ":" + port);
    }
}
