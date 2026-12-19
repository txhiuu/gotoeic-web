package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * REST Controller Quản lý Người dùng (WP-6.2).
 * Toàn bộ endpoint /api/users/** được bảo vệ bởi AdminInterceptor + xác thực HttpSession ADMIN phía máy chủ.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private UserDAO userDAO;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getUsers(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "role", required = false) String role,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "isActive", required = false) String isActiveParam,
            HttpServletRequest request) {

        User actingAdmin = resolveAuthenticatedAdmin(request);
        if (actingAdmin == null) {
            return forbidden("Bạn không có quyền truy cập API quản lý người dùng.");
        }

        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            return error(HttpStatus.BAD_REQUEST,
                    "Tham số phân trang không hợp lệ (page >= 1 và 1 <= size <= " + MAX_PAGE_SIZE + ").");
        }

        String normalizedRole = normalizeRoleFilter(role);
        if ("INVALID".equals(normalizedRole)) {
            return error(HttpStatus.BAD_REQUEST, "Vai trò lọc không hợp lệ (chỉ hỗ trợ ALL, ADMIN hoặc STUDENT).");
        }

        String statusInput = (isActiveParam != null && !isActiveParam.isBlank()) ? isActiveParam : status;
        Boolean activeFilter;
        try {
            activeFilter = parseActiveFilter(statusInput);
        } catch (IllegalArgumentException ex) {
            return error(HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        String normalizedSearch = search != null ? search.trim() : null;
        long totalItems = userDAO.countAdminUsers(normalizedSearch, normalizedRole, activeFilter);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / size));
        long offsetLong = (long) (page - 1) * size;

        List<Map<String, Object>> items;
        if (offsetLong >= totalItems || totalItems == 0) {
            items = List.of();
        } else {
            items = userDAO.findAdminUsers(normalizedSearch, normalizedRole, activeFilter, size, (int) offsetLong)
                    .stream()
                    .map(UserController::toSafeUserMap)
                    .toList();
        }

        Map<String, Long> summary = userDAO.getAdminUserSummary();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("items", items);
        body.put("page", page);
        body.put("size", size);
        body.put("totalItems", totalItems);
        body.put("totalPages", totalPages);
        body.put("summary", summary);

        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(totalItems))
                .body(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getUserById(
            @PathVariable("id") int id,
            HttpServletRequest request) {

        User actingAdmin = resolveAuthenticatedAdmin(request);
        if (actingAdmin == null) {
            return forbidden("Bạn không có quyền truy cập thông tin tài khoản này.");
        }
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID người dùng phải lớn hơn 0.");
        }

        Optional<User> targetOpt = userDAO.findById(id);
        if (targetOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng có id = " + id);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("user", toSafeUserMap(targetOpt.get()));
        return ResponseEntity.ok(body);
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateUserStatus(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {

        User actingAdmin = resolveAuthenticatedAdmin(request);
        if (actingAdmin == null) {
            return forbidden("Chỉ Quản trị viên đang hoạt động mới được phép thay đổi trạng thái tài khoản.");
        }
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID người dùng phải lớn hơn 0.");
        }

        Boolean targetActive = extractTargetActiveFlag(payload);
        if (targetActive == null) {
            return error(HttpStatus.BAD_REQUEST, "Vui lòng truyền giá trị boolean hợp lệ cho isActive.");
        }

        Optional<User> targetOpt = userDAO.findById(id);
        if (targetOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng có id = " + id);
        }
        User targetUser = targetOpt.get();

        if (!targetActive && targetUser.getId() == actingAdmin.getId()) {
            return error(HttpStatus.BAD_REQUEST, "Không thể tự khóa tài khoản Quản trị viên đang đăng nhập.");
        }

        int rows = userDAO.updateActiveStatus(id, targetActive);
        if (rows == 0) {
            if (!targetActive && "ADMIN".equalsIgnoreCase(targetUser.getRole())) {
                return error(HttpStatus.CONFLICT,
                        "Không thể khóa Quản trị viên hoạt động cuối cùng trong hệ thống.");
            }
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Cập nhật trạng thái tài khoản thất bại.");
        }

        User updatedUser = userDAO.findById(id).orElse(targetUser);
        updatedUser.setIsActive(targetActive);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", targetActive ? "Đã mở khóa tài khoản thành công." : "Đã khóa tài khoản thành công.");
        body.put("user", toSafeUserMap(updatedUser));
        return ResponseEntity.ok(body);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch() {
        return error(HttpStatus.BAD_REQUEST, "Tham số định danh hoặc phân trang không hợp lệ.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableBody() {
        return error(HttpStatus.BAD_REQUEST, "Dữ liệu JSON gửi lên không hợp lệ.");
    }

    private User resolveAuthenticatedAdmin(HttpServletRequest request) {
        if (sessionAuthService != null) {
            return sessionAuthService.resolveActiveAdmin(request);
        }
        if (request == null) {
            return null;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object userIdObj = session.getAttribute(AuthSessionHelper.ATTR_USER_ID);
        Object roleObj = session.getAttribute(AuthSessionHelper.ATTR_USER_ROLE);
        if (!(userIdObj instanceof Integer sessionUserId) || roleObj == null
                || !"ADMIN".equalsIgnoreCase(String.valueOf(roleObj))) {
            return null;
        }

        Optional<User> dbUserOpt = userDAO.findById(sessionUserId);
        if (dbUserOpt.isEmpty() || !dbUserOpt.get().getIsActive()
                || !"ADMIN".equalsIgnoreCase(dbUserOpt.get().getRole())) {
            session.invalidate();
            return null;
        }
        return dbUserOpt.get();
    }

    private static Map<String, Object> toSafeUserMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("email", user.getEmail());
        map.put("fullName", user.getFullName());
        map.put("role", user.getRole());
        map.put("isActive", user.getIsActive());
        map.put("createdAt", user.getCreatedAt());
        return map;
    }

    private String normalizeRoleFilter(String role) {
        if (role == null || role.isBlank() || "ALL".equalsIgnoreCase(role.trim())) {
            return null;
        }
        String upper = role.trim().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(upper) || "STUDENT".equals(upper)) {
            return upper;
        }
        return "INVALID";
    }

    private Boolean parseActiveFilter(String statusInput) {
        if (statusInput == null || statusInput.isBlank() || "ALL".equalsIgnoreCase(statusInput.trim())) {
            return null;
        }
        String normalized = statusInput.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ACTIVE", "TRUE" -> Boolean.TRUE;
            case "INACTIVE", "LOCKED", "FALSE" -> Boolean.FALSE;
            default -> throw new IllegalArgumentException(
                    "Trạng thái lọc không hợp lệ (chỉ hỗ trợ ALL, ACTIVE hoặc INACTIVE).");
        };
    }

    private Boolean extractTargetActiveFlag(Map<String, Object> payload) {
        if (payload == null) {
            return null;
        }
        Object raw = payload.containsKey("isActive") ? payload.get("isActive") : payload.get("active");
        if (raw instanceof Boolean b) {
            return b;
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> forbidden(String message) {
        return error(HttpStatus.FORBIDDEN, message);
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
