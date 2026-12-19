package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.Arrays;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cài đặt tầng nghiệp vụ (Service Implementation) cho Use Case Đăng nhập
 * Khớp với Sequence Diagram 1: DangNhapController -> NGUOIDUNG (UserDAO)
 */
@Service
public class DangNhapServiceImpl implements DangNhapService {

    private static final Logger log = LoggerFactory.getLogger(DangNhapServiceImpl.class);
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final long RESET_TOKEN_TTL_MINUTES = 15L;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    private static final String NEUTRAL_FORGOT_MSG =
            "Nếu email đã được đăng ký và đang hoạt động trong hệ thống, liên kết đặt lại mật khẩu đã được tạo.";

    @Autowired
    private UserDAO userDAO;

    @Autowired(required = false)
    private LoginAttemptService loginAttemptService;

    @Autowired(required = false)
    private PasswordResetDeliveryService passwordResetDeliveryService;

    @Autowired(required = false)
    private Clock clock;

    @Autowired(required = false)
    private Environment environment;

    @Value("${app.env:dev}")
    private String appEnv = "dev";

    @Value("${app.auth.strict-email-check:false}")
    private boolean strictEmailCheck = false;

    @Value("${app.auth.dev-expose-reset-link:false}")
    private boolean devExposeResetLink = false;

    @Value("${app.auth.reset-max-requests-per-window:5}")
    private int resetMaxRequestsPerWindow = 5;

    @Value("${app.auth.reset-min-response-ms:0}")
    private long resetMinResponseMs = 0L;

    private final ConcurrentHashMap<String, Deque<Instant>> resetRequestWindows = new ConcurrentHashMap<>();

    public DangNhapServiceImpl() {}

    public DangNhapServiceImpl(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public DangNhapServiceImpl(UserDAO userDAO, LoginAttemptService loginAttemptService) {
        this.userDAO = userDAO;
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public Map<String, Object> kiemTraDangNhap(String email, String matKhau) {
        Map<String, Object> resp = new HashMap<>();

        if (email == null || matKhau == null || email.trim().isEmpty() || matKhau.trim().isEmpty()) {
            resp.put("success", false);
            resp.put("message", "Vui lòng nhập đầy đủ email và mật khẩu!");
            return resp;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        // 1. Kiểm tra trạng thái tạm khóa brute-force (lưu trong CSDL)
        if (loginAttemptService != null) {
            LoginAttemptService.AttemptStatus lockStatus = loginAttemptService.checkLockStatus(normalizedEmail);
            if (lockStatus.locked()) {
                return buildLockedResponse(
                        lockStatus,
                        "Tài khoản tạm thời bị khóa 5 phút do nhập sai mật khẩu quá 3 lần. Vui lòng thử lại sau "
                                + formatLockRemaining(lockStatus.lockedSeconds()) + "."
                );
            }
        }

        // 2. Truy vấn thông tin người dùng từ CSDL
        Optional<User> userOpt = userDAO.getNGUOIDUNG(normalizedEmail);

        if (userOpt.isPresent()) {
            User user = userOpt.get();

            // Kiểm tra trạng thái khóa quản trị (is_active = false)
            if (!user.getIsActive()) {
                resp.put("success", false);
                resp.put("message", "Tài khoản của bạn đã bị khóa!");
                return resp;
            }

            // Kiểm tra mật khẩu đã mã hóa trong DAO
            if (userDAO.checkLogin(normalizedEmail, matKhau)) {
                if (loginAttemptService != null) {
                    loginAttemptService.recordSuccessfulLogin(normalizedEmail);
                }
                resp.put("success", true);
                resp.put("message", "Đăng nhập thành công!");
                resp.put("role", user.getRole());
                resp.put("vaiTro", user.getRole());
                resp.put("user", user);
                resp.put("nguoiDung", user);
                return resp;
            }
        }

        // 3. Đăng nhập thất bại -> ghi nhận số lần sai vào CSDL & khóa tạm 5 phút nếu đạt 3 lần
        if (loginAttemptService != null) {
            LoginAttemptService.AttemptStatus failStatus = loginAttemptService.recordFailedAttempt(normalizedEmail);
            if (failStatus.locked()) {
                return buildLockedResponse(
                        failStatus,
                        "Bạn đã nhập sai mật khẩu 3 lần liên tiếp. Tài khoản bị tạm khóa trong 5 phút!"
                );
            }
            resp.put("locked", false);
            resp.put("failedAttempts", failStatus.failedAttempts());
            resp.put("soLanSaiConLai", failStatus.remainingAttempts());
            resp.put("remainingAttempts", failStatus.remainingAttempts());
        }

        resp.put("success", false);
        resp.put("message", "Sai tài khoản hoặc mật khẩu!");
        return resp;
    }

    @Override
    public Map<String, Object> dangKy(String email, String matKhau, String fullName) {
        Map<String, Object> resp = new HashMap<>();

        if (email == null || matKhau == null || fullName == null
                || email.trim().isEmpty() || matKhau.trim().isEmpty() || fullName.trim().isEmpty()) {
            resp.put("success", false);
            resp.put("message", "Vui lòng điền đầy đủ thông tin!");
            return resp;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String normalizedName = fullName.trim();
        if (!normalizedEmail.matches(EMAIL_PATTERN)) {
            resp.put("success", false);
            resp.put("message", "Email không đúng định dạng.");
            return resp;
        }
        if (normalizedName.length() < 2 || normalizedName.length() > 100
                || normalizedName.contains("<") || normalizedName.contains(">")) {
            resp.put("success", false);
            resp.put("message", "Họ tên phải từ 2 đến 100 ký tự hợp lệ.");
            return resp;
        }
        if (matKhau.length() < MIN_PASSWORD_LENGTH) {
            resp.put("success", false);
            resp.put("message", "Mật khẩu phải có ít nhất " + MIN_PASSWORD_LENGTH + " ký tự.");
            return resp;
        }
        if (userDAO.getNGUOIDUNG(normalizedEmail).isPresent()) {
            resp.put("success", false);
            resp.put("message", "Email đã được sử dụng!");
            return resp;
        }

        if (userDAO.registerUser(normalizedEmail, matKhau, normalizedName)) {
            resp.put("success", true);
            resp.put("message", "Đăng ký thành công!");
            return resp;
        }

        resp.put("success", false);
        resp.put("message", "Email đã được sử dụng hoặc có lỗi xảy ra!");
        return resp;
    }

    @Override
    public Optional<User> getNGUOIDUNG(String email) {
        return userDAO.getNGUOIDUNG(email);
    }

    @Override
    public Map<String, Object> getProfile(int userId) {
        Optional<User> userOpt = requireActiveUser(userId);
        if (userOpt.isEmpty()) {
            return inactiveSessionResponse();
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", true);
        resp.put("user", toSafeProfile(userOpt.get()));
        return resp;
    }

    @Override
    public Map<String, Object> updateProfile(int userId, String fullName) {
        Optional<User> userOpt = requireActiveUser(userId);
        if (userOpt.isEmpty()) {
            return inactiveSessionResponse();
        }
        String trimmedName = fullName != null ? fullName.trim() : "";
        if (trimmedName.isEmpty()) {
            return failureResponse("Họ tên không được để trống.");
        }
        if (trimmedName.length() < 2 || trimmedName.length() > 100
                || trimmedName.contains("<") || trimmedName.contains(">")) {
            return failureResponse("Họ tên phải từ 2 đến 100 ký tự hợp lệ.");
        }

        int updatedRows = userDAO.updateProfile(userId, trimmedName);
        if (updatedRows <= 0) {
            return failureResponse("Không thể cập nhật thông tin cá nhân lúc này.");
        }
        Optional<User> reloaded = userDAO.findById(userId);
        if (reloaded.isEmpty()) {
            return inactiveSessionResponse();
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", true);
        resp.put("message", "Cập nhật thành công!");
        resp.put("user", toSafeProfile(reloaded.get()));
        return resp;
    }

    @Override
    public Map<String, Object> changePassword(int userId, String currentPassword, String newPassword, String confirmPassword) {
        Optional<User> userOpt = requireActiveUser(userId);
        if (userOpt.isEmpty()) {
            return inactiveSessionResponse();
        }
        if (currentPassword == null || currentPassword.isEmpty() || newPassword == null || newPassword.isEmpty()) {
            return failureResponse("Vui lòng nhập đầy đủ mật khẩu hiện tại và mật khẩu mới.");
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            return failureResponse("Mật khẩu mới phải có ít nhất " + MIN_PASSWORD_LENGTH + " ký tự.");
        }
        if (confirmPassword != null && !newPassword.equals(confirmPassword)) {
            return failureResponse("Mật khẩu xác nhận không khớp.");
        }
        User user = userOpt.get();
        if (!userDAO.checkLogin(user.getEmail(), currentPassword)) {
            return failureResponse("Mật khẩu hiện tại không chính xác.");
        }
        if (newPassword.equals(currentPassword)) {
            return failureResponse("Mật khẩu mới không được trùng với mật khẩu hiện tại.");
        }

        int updated = userDAO.updatePassword(userId, newPassword);
        if (updated <= 0) {
            return failureResponse("Không thể đổi mật khẩu lúc này.");
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", true);
        resp.put("message", "Đổi mật khẩu thành công!");
        return resp;
    }

    @Override
    public Map<String, Object> requestPasswordReset(String email, String appBaseUrl) {
        String normalizedEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        if (normalizedEmail.isEmpty() || !normalizedEmail.matches(EMAIL_PATTERN)) {
            return failureResponse("Email không đúng định dạng.");
        }

        Instant now = effectiveClock().instant();
        if (isResetRateLimited(normalizedEmail, now)) {
            Map<String, Object> limited = new LinkedHashMap<>();
            limited.put("success", false);
            limited.put("rateLimited", true);
            limited.put("message", "Bạn đã gửi quá nhiều yêu cầu đặt lại mật khẩu. Vui lòng thử lại sau ít phút.");
            return limited;
        }

        if (passwordResetDeliveryService != null && passwordResetDeliveryService.isMailEnabled()) {
            try {
                passwordResetDeliveryService.verifyTransportReady();
            } catch (IllegalStateException ex) {
                return serviceUnavailableResponse(ex.getMessage());
            }
        }

        boolean effectiveStrictCheck = strictEmailCheck && !isProductionEnvironment();
        long startedNanos = System.nanoTime();
        boolean mailActive = passwordResetDeliveryService != null && passwordResetDeliveryService.isMailEnabled();

        Optional<User> userOpt = userDAO.getNGUOIDUNG(normalizedEmail);
        if (userOpt.isEmpty()) {
            if (effectiveStrictCheck) {
                return failureResponse("Email không tồn tại trong hệ thống.");
            }
            simulateEqualWorkAndDelay(normalizedEmail, startedNanos, mailActive);
            return neutralForgotResponse();
        }

        User user = userOpt.get();
        if (!user.getIsActive()) {
            if (effectiveStrictCheck) {
                return failureResponse("Tài khoản của bạn đã bị khóa!");
            }
            simulateEqualWorkAndDelay(normalizedEmail, startedNanos, mailActive);
            return neutralForgotResponse();
        }

        byte[] tokenBytes = new byte[32];
        SECURE_RANDOM.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = sha256Hex(rawToken);
        Instant expiresAtInstant = now.plus(RESET_TOKEN_TTL_MINUTES, ChronoUnit.MINUTES);

        userDAO.saveResetToken(user.getId(), tokenHash, Timestamp.from(expiresAtInstant));

        String sanitizedBase = (appBaseUrl == null || appBaseUrl.isBlank())
                ? ""
                : appBaseUrl.replaceAll("/+$", "");
        String resetUrl = sanitizedBase + "/reset-password?token=" + rawToken;

        try {
            if (passwordResetDeliveryService != null) {
                passwordResetDeliveryService.sendResetLink(user.getEmail(), user.getFullName(), resetUrl, expiresAtInstant);
            } else {
                log.info("[WP-4 RESET NOTICE] Tạo liên kết đặt lại mật khẩu (hết hạn: {}, token ẩn khỏi log).",
                        expiresAtInstant);
            }
        } catch (IllegalStateException ex) {
            userDAO.saveResetToken(user.getId(), null, null);
            return serviceUnavailableResponse(ex.getMessage());
        }

        equalizeDelayIfNeeded(startedNanos, mailActive);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", true);
        resp.put("message", effectiveStrictCheck
                ? "Vui lòng kiểm tra email để đặt lại mật khẩu."
                : NEUTRAL_FORGOT_MSG);
        if (canExposeDemoResetLink()) {
            resp.put("demoResetUrl", resetUrl);
            resp.put("expiresAt", expiresAtInstant.toString());
        }
        return resp;
    }

    @Override
    public Map<String, Object> validateResetToken(String rawToken) {
        Optional<User> userOpt = findValidResetTokenOwner(rawToken);
        if (userOpt.isEmpty()) {
            Map<String, Object> invalid = new LinkedHashMap<>();
            invalid.put("valid", false);
            invalid.put("success", false);
            invalid.put("message", "Đường link không hợp lệ hoặc đã hết hạn.");
            return invalid;
        }
        Map<String, Object> valid = new LinkedHashMap<>();
        valid.put("valid", true);
        valid.put("success", true);
        valid.put("message", "Liên kết đặt lại mật khẩu hợp lệ.");
        return valid;
    }

    @Override
    public Map<String, Object> resetPassword(String rawToken, String newPassword, String confirmPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            return failureResponse("Đường link không hợp lệ hoặc đã hết hạn.");
        }
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            return failureResponse("Mật khẩu mới phải có ít nhất " + MIN_PASSWORD_LENGTH + " ký tự.");
        }
        if (confirmPassword != null && !newPassword.equals(confirmPassword)) {
            return failureResponse("Mật khẩu xác nhận không khớp.");
        }

        String tokenHash = sha256Hex(rawToken.trim());
        Optional<User> ownerOpt = userDAO.findByResetTokenHash(tokenHash);
        Instant now = effectiveClock().instant();
        if (ownerOpt.isEmpty() || !isTokenRowUsable(ownerOpt.get(), now)) {
            return failureResponse("Đường link không hợp lệ hoặc đã hết hạn.");
        }

        boolean consumed = userDAO.consumeResetTokenAndUpdatePassword(tokenHash, newPassword, Timestamp.from(now));
        if (!consumed) {
            return failureResponse("Đường link không hợp lệ hoặc đã hết hạn.");
        }

        if (loginAttemptService != null) {
            loginAttemptService.recordSuccessfulLogin(ownerOpt.get().getEmail());
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", true);
        resp.put("message", "Đặt lại mật khẩu thành công!");
        return resp;
    }

    public void setClock(Clock clock) {
        this.clock = clock;
    }

    public void setStrictEmailCheck(boolean strictEmailCheck) {
        this.strictEmailCheck = strictEmailCheck;
    }

    public void setDevExposeResetLink(boolean devExposeResetLink) {
        this.devExposeResetLink = devExposeResetLink;
    }

    public void setAppEnv(String appEnv) {
        this.appEnv = appEnv;
    }

    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    private boolean isProductionEnvironment() {
        if (appEnv != null) {
            String normalized = appEnv.trim().toLowerCase(Locale.ROOT);
            if ("prod".equals(normalized) || "production".equals(normalized)) {
                return true;
            }
        }
        if (environment != null) {
            return Arrays.stream(environment.getActiveProfiles())
                    .map(p -> p.trim().toLowerCase(Locale.ROOT))
                    .anyMatch(p -> "prod".equals(p) || "production".equals(p));
        }
        return false;
    }

    private boolean isLocalOrDevEnvironment() {
        if (isProductionEnvironment()) {
            return false;
        }
        String normalizedAppEnv = appEnv != null ? appEnv.trim().toLowerCase(Locale.ROOT) : "";
        boolean appEnvIsDev = normalizedAppEnv.isEmpty()
                || "dev".equals(normalizedAppEnv)
                || "local".equals(normalizedAppEnv)
                || "test".equals(normalizedAppEnv);
        if (!appEnvIsDev) {
            return false;
        }
        if (environment != null) {
            String[] profiles = environment.getActiveProfiles();
            if (profiles.length > 0) {
                return Arrays.stream(profiles)
                        .map(p -> p.trim().toLowerCase(Locale.ROOT))
                        .allMatch(p -> "local".equals(p) || "dev".equals(p) || "test".equals(p) || "default".equals(p));
            }
        }
        return true;
    }

    private boolean canExposeDemoResetLink() {
        if (!devExposeResetLink) {
            return false;
        }
        if (!isLocalOrDevEnvironment()) {
            log.warn("[SECURITY] Tu choi devExposeResetLink vi chi cho phep trong moi truong local/dev.");
            return false;
        }
        return passwordResetDeliveryService == null || !passwordResetDeliveryService.isMailEnabled();
    }

    public void setResetMinResponseMs(long resetMinResponseMs) {
        this.resetMinResponseMs = Math.max(0L, resetMinResponseMs);
    }

    public void setResetMaxRequestsPerWindow(int resetMaxRequestsPerWindow) {
        this.resetMaxRequestsPerWindow = resetMaxRequestsPerWindow;
    }

    public void clearResetRateLimitWindows() {
        resetRequestWindows.clear();
    }

    private Optional<User> requireActiveUser(int userId) {
        Optional<User> opt = userDAO.findById(userId);
        if (opt.isEmpty() || !opt.get().getIsActive()) {
            return Optional.empty();
        }
        return opt;
    }

    private Optional<User> findValidResetTokenOwner(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        String tokenHash = sha256Hex(rawToken.trim());
        Optional<User> opt = userDAO.findByResetTokenHash(tokenHash);
        Instant now = effectiveClock().instant();
        return opt.filter(u -> isTokenRowUsable(u, now));
    }

    private boolean isTokenRowUsable(User user, Instant now) {
        return user.getIsActive()
                && user.getResetTokenExpiresAt() != null
                && user.getResetTokenExpiresAt().toInstant().isAfter(now);
    }

    private boolean isResetRateLimited(String normalizedEmail, Instant now) {
        int limit = resetMaxRequestsPerWindow > 0 ? resetMaxRequestsPerWindow : 5;
        Deque<Instant> timestamps = resetRequestWindows.computeIfAbsent(normalizedEmail, ignored -> new ArrayDeque<>());
        Instant cutoff = now.minus(RESET_TOKEN_TTL_MINUTES, ChronoUnit.MINUTES);
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                return true;
            }
            timestamps.addLast(now);
            return false;
        }
    }

    private Clock effectiveClock() {
        return clock != null ? clock : Clock.systemUTC();
    }

    private Map<String, Object> toSafeProfile(User user) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", user.getId());
        dto.put("email", user.getEmail());
        dto.put("fullName", user.getFullName());
        dto.put("role", user.getRole());
        dto.put("isActive", user.getIsActive());
        dto.put("createdAt", user.getCreatedAt());
        return dto;
    }

    private Map<String, Object> serviceUnavailableResponse(String message) {
        Map<String, Object> unavailable = new LinkedHashMap<>();
        unavailable.put("success", false);
        unavailable.put("serviceUnavailable", true);
        unavailable.put("message", message != null && !message.isBlank()
                ? message
                : "Dịch vụ gửi email đặt lại mật khẩu tạm thời không khả dụng. Vui lòng thử lại sau.");
        return unavailable;
    }

    private void simulateEqualWorkAndDelay(String normalizedEmail, long startedNanos, boolean mailActive) {
        // Băm giả + dựng template giả giúp cân bằng chi phí CPU với nhánh tạo token thật
        sha256Hex("dummy-reset-token:" + normalizedEmail);
        if (mailActive) {
            PasswordResetDeliveryService.buildPlainTextBody("Người dùng", "https://localhost/reset-password?token=dummy");
        }
        equalizeDelayIfNeeded(startedNanos, mailActive);
    }

    private void equalizeDelayIfNeeded(long startedNanos, boolean mailActive) {
        long floorMs = resetMinResponseMs > 0L ? resetMinResponseMs : (mailActive ? 150L : 0L);
        if (floorMs <= 0L) {
            return;
        }
        long elapsedMs = (System.nanoTime() - startedNanos) / 1_000_000L;
        long remainingMs = floorMs - elapsedMs;
        if (remainingMs > 0L) {
            try {
                Thread.sleep(remainingMs);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private Map<String, Object> neutralForgotResponse() {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", true);
        resp.put("message", NEUTRAL_FORGOT_MSG);
        return resp;
    }

    private Map<String, Object> failureResponse(String message) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", false);
        resp.put("message", message);
        return resp;
    }

    private Map<String, Object> inactiveSessionResponse() {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("success", false);
        resp.put("inactiveOrMissing", true);
        resp.put("message", "Phiên đăng nhập không còn hợp lệ hoặc tài khoản đã bị khóa.");
        return resp;
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 không khả dụng", e);
        }
    }

    private Map<String, Object> buildLockedResponse(LoginAttemptService.AttemptStatus status, String message) {
        Map<String, Object> lockedResp = new HashMap<>();
        lockedResp.put("success", false);
        lockedResp.put("locked", true);
        lockedResp.put("lockedSeconds", status.lockedSeconds());
        lockedResp.put("failedAttempts", status.failedAttempts());
        lockedResp.put("soLanSaiConLai", 0);
        lockedResp.put("remainingAttempts", 0);
        lockedResp.put("message", message);
        return lockedResp;
    }

    private String formatLockRemaining(long totalSeconds) {
        long mins = totalSeconds / 60;
        long secs = totalSeconds % 60;
        if (mins > 0) {
            return mins + " phút " + secs + " giây";
        }
        return secs + " giây";
    }
}
