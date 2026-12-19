package com.nhom5.toeicbackend.config;

import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Safely creates the initial ADMIN account from environment variables only if it does not already exist.
 * Never logs raw passwords or BCrypt hashes, and never overwrites an existing user's password or role.
 */
@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);
    private static final int MIN_BOOTSTRAP_PASSWORD_LENGTH = 8;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserDAO userDAO;

    @Value("${app.bootstrap.admin.email:${BOOTSTRAP_ADMIN_EMAIL:}}")
    private String adminEmail = "";

    @Value("${app.bootstrap.admin.password:${BOOTSTRAP_ADMIN_PASSWORD:}}")
    private String adminPassword = "";

    @Value("${app.bootstrap.admin.full-name:${BOOTSTRAP_ADMIN_NAME:GoToeic Administrator}}")
    private String adminFullName = "GoToeic Administrator";

    public AdminBootstrapInitializer(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    @Override
    public void run(ApplicationArguments args) {
        bootstrapAdminIfConfigured();
    }

    public boolean bootstrapAdminIfConfigured() {
        if (isBlank(adminEmail) || isBlank(adminPassword)) {
            log.debug("[BOOTSTRAP] Initial admin bootstrap skipped because BOOTSTRAP_ADMIN_EMAIL or BOOTSTRAP_ADMIN_PASSWORD is not set.");
            return false;
        }

        String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalizedEmail).matches() || normalizedEmail.length() > 255) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_EMAIL has an invalid email format.");
        }

        Optional<User> existing = userDAO.getNGUOIDUNG(normalizedEmail);
        if (existing.isPresent()) {
            log.info("[BOOTSTRAP] Target admin account already exists; keeping existing credentials untouched.");
            return false;
        }

        validateStrongBootstrapPassword(adminPassword);

        String resolvedName = !isBlank(adminFullName) ? adminFullName.trim() : "GoToeic Administrator";
        if (resolvedName.length() < 2 || resolvedName.length() > 100) {
            resolvedName = "GoToeic Administrator";
        }

        User admin = new User();
        admin.setEmail(normalizedEmail);
        admin.setPassword(adminPassword);
        admin.setFullName(resolvedName);
        admin.setRole("ADMIN");
        admin.setIsActive(true);

        try {
            int inserted = userDAO.save(admin);
            if (inserted > 0) {
                log.info("[BOOTSTRAP] Initial admin account created securely with BCrypt hashing.");
                return true;
            }
            return false;
        } catch (DataIntegrityViolationException ex) {
            log.info("[BOOTSTRAP] Initial admin account was concurrently initialized; keeping existing record.");
            return false;
        }
    }

    private static void validateStrongBootstrapPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().length() < MIN_BOOTSTRAP_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_PASSWORD must be at least " + MIN_BOOTSTRAP_PASSWORD_LENGTH + " non-whitespace characters.");
        }
        boolean hasLetter = false;
        boolean hasDigitOrSymbol = false;
        for (int i = 0; i < rawPassword.length(); i++) {
            char ch = rawPassword.charAt(i);
            if (Character.isLetter(ch)) {
                hasLetter = true;
            } else if (Character.isDigit(ch) || !Character.isWhitespace(ch)) {
                hasDigitOrSymbol = true;
            }
        }
        if (!hasLetter || !hasDigitOrSymbol) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_PASSWORD must combine letters with numbers or special characters.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
