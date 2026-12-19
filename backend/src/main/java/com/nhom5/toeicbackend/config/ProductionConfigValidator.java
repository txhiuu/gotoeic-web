package com.nhom5.toeicbackend.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Production safety guard: fails fast if critical Neon DB or security settings are missing or unsafe.
 */
@Component
@Profile("prod")
public class ProductionConfigValidator {

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${spring.datasource.username:}")
    private String datasourceUsername;

    @Value("${spring.datasource.password:}")
    private String datasourcePassword;

    @Value("${app.env:dev}")
    private String appEnv;

    @Value("${app.auth.dev-expose-reset-link:false}")
    private boolean devExposeResetLink;

    @Value("${app.cors.allowed-origins:}")
    private String corsAllowedOrigins;

    @PostConstruct
    public void validate() {
        if (isBlank(datasourceUrl)) {
            throw new IllegalStateException("Production profile requires DB_URL (or SPRING_DATASOURCE_URL).");
        }
        String lowerUrl = datasourceUrl.trim().toLowerCase(Locale.ROOT);
        if (!lowerUrl.startsWith("jdbc:postgresql://")) {
            throw new IllegalStateException("Production profile requires a PostgreSQL JDBC URL.");
        }
        if (lowerUrl.contains("//localhost") || lowerUrl.contains("//127.0.0.1")) {
            throw new IllegalStateException("Production profile forbids local PostgreSQL fallback (localhost/127.0.0.1).");
        }
        if (lowerUrl.contains("sslmode=disable")) {
            throw new IllegalStateException("Production PostgreSQL connection must require SSL (cannot use sslmode=disable).");
        }
        if (isBlank(datasourceUsername) || isBlank(datasourcePassword)) {
            throw new IllegalStateException("Production profile requires DB_USERNAME and DB_PASSWORD.");
        }
        if (!"prod".equalsIgnoreCase(appEnv != null ? appEnv.trim() : "")) {
            throw new IllegalStateException("Production profile requires app.env=prod.");
        }
        if (devExposeResetLink) {
            throw new IllegalStateException("app.auth.dev-expose-reset-link must remain false in production.");
        }
        if (corsAllowedOrigins != null && corsAllowedOrigins.contains("*")) {
            throw new IllegalStateException("Wildcard CORS origins are forbidden in production.");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
