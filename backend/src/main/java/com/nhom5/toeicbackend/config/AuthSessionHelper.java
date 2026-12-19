package com.nhom5.toeicbackend.config;

import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.springframework.web.util.WebUtils;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tiện ích quản lý HttpSession và CSRF token thống nhất giữa AuthController, DangNhapController, CsrfInterceptor và AdminInterceptor.
 */
public final class AuthSessionHelper {

    public static final String ATTR_USER_ROLE = "userRole";
    public static final String ATTR_USER_EMAIL = "userEmail";
    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_USER_NAME = "userName";
    public static final String ATTR_CSRF_TOKEN = "csrfToken";
    public static final String ATTR_PRACTICE_SCOPES = "practiceScopes";
    public static final String CSRF_HEADER_NAME = "X-CSRF-TOKEN";

    private static final int MAX_PRACTICE_SCOPES_PER_SESSION = 12;

    public record IssuedPracticeScope(
            Integer examId,
            String skill,
            List<String> parts,
            Integer topicId,
            Integer levelId,
            Integer limit,
            List<Integer> questionIds
    ) implements Serializable {
    }

    private static final int CSRF_TOKEN_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AuthSessionHelper() {
    }

    public static void bindAuthenticatedSession(HttpServletRequest request, Map<String, Object> loginResult, String fallbackEmail) {
        if (request == null || loginResult == null || !Boolean.TRUE.equals(loginResult.get("success"))) {
            return;
        }
        HttpSession existing = request.getSession(false);
        HttpSession session;
        if (existing != null) {
            request.changeSessionId();
            session = request.getSession(false);
        } else {
            session = request.getSession(true);
        }
        if (session == null) {
            return;
        }

        session.setAttribute(ATTR_USER_ROLE, loginResult.get("role"));
        String normalizedEmail = fallbackEmail != null ? fallbackEmail.trim().toLowerCase() : null;
        session.setAttribute(ATTR_USER_EMAIL, normalizedEmail);

        Object userObj = loginResult.get("user");
        if (userObj instanceof User user) {
            session.setAttribute(ATTR_USER_ID, user.getId());
            session.setAttribute(ATTR_USER_NAME, user.getFullName());
            if (user.getEmail() != null) {
                session.setAttribute(ATTR_USER_EMAIL, user.getEmail());
            }
        }

        rotateCsrfToken(session);
    }

    public static String ensureCsrfToken(HttpServletRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("HttpServletRequest không được null khi cấp CSRF token.");
        }
        HttpSession session = request.getSession(true);
        Object mutex = WebUtils.getSessionMutex(session);
        synchronized (mutex) {
            String existing = getSessionCsrfToken(session);
            if (existing != null) {
                return existing;
            }
            String fresh = generateCsrfToken();
            session.setAttribute(ATTR_CSRF_TOKEN, fresh);
            return fresh;
        }
    }

    public static String rotateCsrfToken(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object mutex = WebUtils.getSessionMutex(session);
        synchronized (mutex) {
            String fresh = generateCsrfToken();
            session.setAttribute(ATTR_CSRF_TOKEN, fresh);
            return fresh;
        }
    }

    public static String getSessionCsrfToken(HttpSession session) {
        if (session == null) {
            return null;
        }
        try {
            Object value = session.getAttribute(ATTR_CSRF_TOKEN);
            if (value instanceof String token && !token.isBlank()) {
                return token;
            }
            return null;
        } catch (IllegalStateException ex) {
            return null;
        }
    }

    public static boolean isValidCsrfToken(HttpSession session, String providedToken) {
        String expected = getSessionCsrfToken(session);
        if (expected == null || providedToken == null || providedToken.isBlank()) {
            return false;
        }
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = providedToken.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, actualBytes);
    }

    private static String generateCsrfToken() {
        byte[] bytes = new byte[CSRF_TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static HttpServletRequest currentHttpRequestOrNull() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest();
        }
        return null;
    }

    public static boolean isAdmin(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        try {
            WebApplicationContext wac = request.getServletContext() != null
                    ? WebApplicationContextUtils.getWebApplicationContext(request.getServletContext())
                    : null;
            if (wac != null) {
                SessionAuthService authService = wac.getBeanProvider(SessionAuthService.class).getIfAvailable();
                if (authService != null) {
                    return authService.isAdmin(request);
                }
            }
        } catch (RuntimeException ignored) {
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public static String storePracticeScope(HttpServletRequest request, IssuedPracticeScope scope) {
        if (request == null || scope == null) {
            return null;
        }
        HttpSession session = request.getSession(true);
        String token = UUID.randomUUID().toString();
        Object mutex = WebUtils.getSessionMutex(session);
        synchronized (mutex) {
            Map<String, IssuedPracticeScope> map = null;
            Object existing = session.getAttribute(ATTR_PRACTICE_SCOPES);
            if (existing instanceof Map<?, ?> rawMap) {
                map = new LinkedHashMap<>((Map<String, IssuedPracticeScope>) rawMap);
            } else {
                map = new LinkedHashMap<>();
            }
            while (map.size() >= MAX_PRACTICE_SCOPES_PER_SESSION) {
                String oldestKey = map.keySet().iterator().next();
                map.remove(oldestKey);
            }
            map.put(token, scope);
            session.setAttribute(ATTR_PRACTICE_SCOPES, map);
        }
        return token;
    }

    public static IssuedPracticeScope findPracticeScope(HttpServletRequest request, String token) {
        if (request == null || token == null || token.isBlank()) {
            return null;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        try {
            Object existing = session.getAttribute(ATTR_PRACTICE_SCOPES);
            if (existing instanceof Map<?, ?> rawMap) {
                Object value = rawMap.get(token.trim());
                if (value instanceof IssuedPracticeScope scope) {
                    return scope;
                }
            }
        } catch (IllegalStateException ignored) {
        }
        return null;
    }
}
