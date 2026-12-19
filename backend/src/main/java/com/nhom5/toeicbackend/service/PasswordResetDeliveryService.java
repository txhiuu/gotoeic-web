package com.nhom5.toeicbackend.service;

import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;

/**
 * Dịch vụ gửi email đặt lại mật khẩu (WP-4 & WP-4B).
 * - Gửi email HTML + text fallback thực tế qua JavaMailSender khi APP_MAIL_ENABLED=true.
 * - Không bao giờ ghi raw reset token, reset URL, mật khẩu SMTP hoặc lỗi tài khoản chi tiết vào log.
 * - Hỗ trợ fail-fast khi khởi động nếu môi trường production bật email nhưng thiếu cấu hình SMTP.
 */
@Service
public class PasswordResetDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetDeliveryService.class);

    @Autowired(required = false)
    private JavaMailSender javaMailSender;

    @Autowired(required = false)
    private Environment environment;

    private volatile boolean mailEnabled;

    @Value("${app.mail.from:}")
    private String mailFrom = "";

    @Value("${spring.mail.host:}")
    private String mailHost = "";

    @Value("${spring.mail.port:587}")
    private int mailPort = 587;

    @Value("${spring.mail.username:}")
    private String mailUsername = "";

    @Value("${spring.mail.password:}")
    private String mailPassword = "";

    @Value("${spring.mail.properties.mail.smtp.auth:true}")
    private boolean smtpAuth = true;

    @Value("${app.env:dev}")
    private String appEnv = "dev";

    @Autowired
    public PasswordResetDeliveryService(@Value("${app.mail.enabled:false}") boolean mailEnabled) {
        this.mailEnabled = mailEnabled;
    }

    @PostConstruct
    public void validateProductionConfiguration() {
        if (isProductionEnvironment() && mailEnabled && !isSmtpConfigured()) {
            throw new IllegalStateException(
                    "Môi trường production bật APP_MAIL_ENABLED=true nhưng thiếu cấu hình SMTP bắt buộc "
                            + "(MAIL_HOST, MAIL_PORT, MAIL_FROM/MAIL_USERNAME/MAIL_PASSWORD)."
            );
        }
    }

    public boolean isMailEnabled() {
        return mailEnabled;
    }

    public void setMailEnabled(boolean mailEnabled) {
        this.mailEnabled = mailEnabled;
    }

    public void setJavaMailSender(JavaMailSender javaMailSender) {
        this.javaMailSender = javaMailSender;
    }

    public JavaMailSender getJavaMailSender() {
        return javaMailSender;
    }

    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    public void setAppEnv(String appEnv) {
        this.appEnv = appEnv;
    }

    public void setMailFrom(String mailFrom) {
        this.mailFrom = mailFrom;
    }

    public void setMailHost(String mailHost) {
        this.mailHost = mailHost;
    }

    public void setMailPort(int mailPort) {
        this.mailPort = mailPort;
    }

    public void setMailUsername(String mailUsername) {
        this.mailUsername = mailUsername;
    }

    public void setMailPassword(String mailPassword) {
        this.mailPassword = mailPassword;
    }

    public void setSmtpAuth(boolean smtpAuth) {
        this.smtpAuth = smtpAuth;
    }

    public boolean isSmtpConfigured() {
        if (javaMailSender == null) {
            return false;
        }
        String effectiveHost = resolveEffectiveHost();
        int effectivePort = resolveEffectivePort();
        String effectiveUsername = resolveEffectiveUsername();
        String effectivePassword = resolveEffectivePassword();
        boolean effectiveAuth = resolveEffectiveAuth();
        String effectiveFrom = resolveEffectiveFrom(effectiveUsername);

        if (isBlank(effectiveHost) || effectivePort <= 0 || isBlank(effectiveFrom)) {
            return false;
        }
        if (effectiveAuth && (isBlank(effectiveUsername) || isBlank(effectivePassword))) {
            return false;
        }
        return true;
    }

    /**
     * Kiểm tra kết nối và xác thực SMTP trước khi tra cứu tài khoản người dùng,
     * tránh phân biệt phản hồi giữa email tồn tại và không tồn tại khi SMTP gặp sự cố.
     */
    public void verifyTransportReady() {
        if (!mailEnabled) {
            return;
        }
        if (!isSmtpConfigured()) {
            throw new IllegalStateException(
                    "Dịch vụ gửi email đặt lại mật khẩu qua SMTP chưa sẵn sàng trên máy chủ."
            );
        }
        if (javaMailSender instanceof JavaMailSenderImpl impl) {
            try {
                impl.testConnection();
            } catch (MessagingException | MailException ex) {
                logSanitizedSmtpError(ex);
                throw new IllegalStateException(
                        "Dịch vụ gửi email đặt lại mật khẩu tạm thời không khả dụng. Vui lòng thử lại sau."
                );
            }
        }
    }

    public void sendResetLink(String email, String fullName, String resetUrl, Instant expiresAt) {
        if (!mailEnabled) {
            log.info("[WP-4 RESET NOTICE] Tạo liên kết đặt lại mật khẩu cho {} (hết hạn: {}, SMTP=off, token ẩn khỏi log).",
                    maskEmail(email), expiresAt);
            return;
        }
        if (!isSmtpConfigured()) {
            throw new IllegalStateException(
                    "Dịch vụ gửi email đặt lại mật khẩu qua SMTP chưa sẵn sàng trên máy chủ."
            );
        }

        String effectiveFrom = resolveEffectiveFrom(resolveEffectiveUsername());
        String plainTextBody = buildPlainTextBody(fullName, resetUrl);
        String htmlBody = buildHtmlBody(fullName, resetUrl);

        try {
            MimeMessage mimeMessage = javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(effectiveFrom, "GoToeic Support");
            helper.setTo(email);
            helper.setSubject("[GoToeic] Đặt lại mật khẩu tài khoản của bạn");
            helper.setText(plainTextBody, htmlBody);
            javaMailSender.send(mimeMessage);
            log.info("[WP-4B SMTP] Đã gửi email đặt lại mật khẩu tới {} (hết hạn: {}, token ẩn khỏi log).",
                    maskEmail(email), expiresAt);
        } catch (MessagingException | UnsupportedEncodingException | RuntimeException ex) {
            logSanitizedSmtpError(ex);
            throw new IllegalStateException(
                    "Dịch vụ gửi email đặt lại mật khẩu tạm thời không khả dụng. Vui lòng thử lại sau."
            );
        }
    }

    public static String buildPlainTextBody(String fullName, String resetUrl) {
        String displayName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "bạn";
        return "Xin chào " + displayName + ",\n\n"
                + "GoToeic đã nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn.\n"
                + "Vui lòng mở liên kết dưới đây (hiệu lực trong 15 phút và chỉ sử dụng được 1 lần):\n\n"
                + resetUrl + "\n\n"
                + "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này. Mật khẩu hiện tại của bạn vẫn được giữ nguyên.\n\n"
                + "Trân trọng,\nĐội ngũ GoToeic";
    }

    public static String buildHtmlBody(String fullName, String resetUrl) {
        String safeName = HtmlUtils.htmlEscape((fullName != null && !fullName.isBlank()) ? fullName.trim() : "bạn");
        String safeUrl = HtmlUtils.htmlEscape(resetUrl);
        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"></head>
                <body style="margin:0;padding:24px;background-color:#f4f6fb;font-family:Arial,Helvetica,sans-serif;color:#1e293b;">
                  <div style="max-width:560px;margin:0 auto;background:#ffffff;border-radius:16px;overflow:hidden;border:1px solid #e2e8f0;">
                    <div style="background:#16204f;padding:20px 24px;color:#ffffff;">
                      <h1 style="margin:0;font-size:20px;font-weight:700;color:#ffc933;">GoToeic</h1>
                      <p style="margin:4px 0 0;font-size:13px;color:#e2e8f0;">Yêu cầu đặt lại mật khẩu tài khoản</p>
                    </div>
                    <div style="padding:24px;line-height:1.6;font-size:14px;">
                      <p style="margin-top:0;">Xin chào <strong>%s</strong>,</p>
                      <p>Chúng tôi đã nhận được yêu cầu đặt lại mật khẩu cho tài khoản GoToeic của bạn. Nhấn nút bên dưới để đặt mật khẩu mới:</p>
                      <div style="margin:24px 0;text-align:center;">
                        <a href="%s" style="display:inline-block;background:#16204f;color:#ffffff;text-decoration:none;font-weight:700;padding:12px 24px;border-radius:10px;font-size:14px;">Đặt lại mật khẩu</a>
                      </div>
                      <p style="font-size:13px;color:#475569;">Liên kết có hiệu lực trong <strong>15 phút</strong> và chỉ sử dụng được <strong>một lần</strong>. Nếu nút không hoạt động, hãy sao chép đường dẫn sau vào trình duyệt:</p>
                      <p style="word-break:break-all;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:10px 12px;font-size:12px;color:#0f172a;">%s</p>
                      <p style="font-size:12px;color:#64748b;margin-bottom:0;">Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email. Mật khẩu hiện tại của bạn sẽ không bị thay đổi.</p>
                    </div>
                  </div>
                </body>
                </html>
                """.formatted(safeName, safeUrl, safeUrl);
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

    private String resolveEffectiveHost() {
        if (javaMailSender instanceof JavaMailSenderImpl impl && !isBlank(impl.getHost())) {
            return impl.getHost();
        }
        return mailHost;
    }

    private int resolveEffectivePort() {
        if (javaMailSender instanceof JavaMailSenderImpl impl && impl.getPort() > 0) {
            return impl.getPort();
        }
        return mailPort;
    }

    private String resolveEffectiveUsername() {
        if (javaMailSender instanceof JavaMailSenderImpl impl && !isBlank(impl.getUsername())) {
            return impl.getUsername();
        }
        return mailUsername;
    }

    private String resolveEffectivePassword() {
        if (javaMailSender instanceof JavaMailSenderImpl impl && !isBlank(impl.getPassword())) {
            return impl.getPassword();
        }
        return mailPassword;
    }

    private boolean resolveEffectiveAuth() {
        if (javaMailSender instanceof JavaMailSenderImpl impl) {
            Object raw = impl.getJavaMailProperties().get("mail.smtp.auth");
            if (raw != null) {
                return Boolean.parseBoolean(String.valueOf(raw));
            }
        }
        return smtpAuth;
    }

    private String resolveEffectiveFrom(String effectiveUsername) {
        return !isBlank(mailFrom) ? mailFrom.trim() : (!isBlank(effectiveUsername) ? effectiveUsername.trim() : "");
    }

    private void logSanitizedSmtpError(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        // Không ghi ex.getMessage(), email, token hoặc credentials vào log
        log.error("[WP-4B SMTP ERROR] Không thể gửi email đặt lại mật khẩu qua SMTP (loại: {}, nguyên nhân: {}).",
                ex.getClass().getSimpleName(), root.getClass().getSimpleName());
    }

    private static String maskEmail(String email) {
        if (isBlank(email)) {
            return "***";
        }
        int atIdx = email.indexOf('@');
        if (atIdx <= 1) {
            return atIdx > 0 ? ("*" + email.substring(atIdx)) : "***";
        }
        int visible = Math.min(2, atIdx - 1);
        return email.substring(0, visible) + "***" + email.substring(atIdx);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
