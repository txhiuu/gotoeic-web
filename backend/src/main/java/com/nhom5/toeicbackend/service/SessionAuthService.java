package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Xác thực HttpSession tập trung gắn trực tiếp với Database (WP-C):
 * - Kiểm tra users.is_active và users.role theo thời gian thực từ DB.
 * - Vô hiệu hóa ngay HttpSession cũ khi tài khoản bị khóa, bị xóa hoặc bị thay đổi quyền.
 */
@Service
public class SessionAuthService {

    public enum Status {
        UNAUTHENTICATED,
        ACTIVE,
        INACTIVE_OR_MISSING,
        ROLE_CHANGED
    }

    public record SessionValidation(Status status, User user) {
        public boolean isAuthenticated() {
            return status == Status.ACTIVE && user != null;
        }

        public boolean isActiveAdmin() {
            return isAuthenticated() && "ADMIN".equalsIgnoreCase(user.getRole());
        }
    }

    private final UserDAO userDAO;

    public SessionAuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public SessionValidation validateSession(HttpServletRequest request) {
        if (request == null) {
            return new SessionValidation(Status.UNAUTHENTICATED, null);
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return new SessionValidation(Status.UNAUTHENTICATED, null);
        }

        Integer sessionUserId;
        Object roleObj;
        try {
            Object userIdObj = session.getAttribute(AuthSessionHelper.ATTR_USER_ID);
            sessionUserId = (userIdObj instanceof Number n) ? n.intValue() : null;
            roleObj = session.getAttribute(AuthSessionHelper.ATTR_USER_ROLE);
        } catch (IllegalStateException ex) {
            return new SessionValidation(Status.UNAUTHENTICATED, null);
        }

        if (sessionUserId == null) {
            // Cho phép phiên ẩn danh (chỉ chứa CSRF token trước login) không bị ảnh hưởng khi gọi public GET
            if (roleObj != null) {
                invalidateQuietly(session);
                return new SessionValidation(Status.ROLE_CHANGED, null);
            }
            return new SessionValidation(Status.UNAUTHENTICATED, null);
        }

        Optional<User> dbOpt = userDAO.findById(sessionUserId);
        if (dbOpt.isEmpty() || !dbOpt.get().getIsActive()) {
            invalidateQuietly(session);
            return new SessionValidation(Status.INACTIVE_OR_MISSING, null);
        }

        User dbUser = dbOpt.get();
        String sessionRole = roleObj != null ? String.valueOf(roleObj).trim() : null;
        String dbRole = dbUser.getRole() != null ? dbUser.getRole().trim() : null;
        if (sessionRole == null || dbRole == null || !sessionRole.equalsIgnoreCase(dbRole)) {
            // Tài khoản đã bị thay đổi quyền (vd ADMIN -> STUDENT hoặc ngược lại): thu hồi ngay phiên cũ
            invalidateQuietly(session);
            return new SessionValidation(Status.ROLE_CHANGED, null);
        }

        try {
            if (dbUser.getEmail() != null) {
                session.setAttribute(AuthSessionHelper.ATTR_USER_EMAIL, dbUser.getEmail());
            }
            if (dbUser.getFullName() != null) {
                session.setAttribute(AuthSessionHelper.ATTR_USER_NAME, dbUser.getFullName());
            }
        } catch (IllegalStateException ignored) {
            return new SessionValidation(Status.UNAUTHENTICATED, null);
        }

        return new SessionValidation(Status.ACTIVE, dbUser);
    }

    public User requireActiveUser(HttpServletRequest request) {
        SessionValidation validation = validateSession(request);
        return validation.isAuthenticated() ? validation.user() : null;
    }

    public User resolveActiveAdmin(HttpServletRequest request) {
        SessionValidation validation = validateSession(request);
        return validation.isActiveAdmin() ? validation.user() : null;
    }

    public boolean isAdmin(HttpServletRequest request) {
        return resolveActiveAdmin(request) != null;
    }

    public boolean isActiveAdmin(User user) {
        return user != null && user.getIsActive() && "ADMIN".equalsIgnoreCase(user.getRole());
    }

    public Integer resolveActiveSessionUserId(HttpServletRequest request) {
        User user = requireActiveUser(request);
        return user != null ? user.getId() : null;
    }

    public static void invalidateQuietly(HttpSession session) {
        if (session == null) {
            return;
        }
        try {
            session.removeAttribute(AuthSessionHelper.ATTR_CSRF_TOKEN);
            session.invalidate();
        } catch (IllegalStateException ignored) {
        }
    }
}
