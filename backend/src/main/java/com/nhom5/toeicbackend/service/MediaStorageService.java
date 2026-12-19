package com.nhom5.toeicbackend.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Storage abstraction for runtime uploads (student speaking recordings & admin media uploads).
 * Supports local filesystem ("local") for dev/test and Cloudflare R2 S3-compatible storage ("r2") for production.
 */
@Service
public class MediaStorageService {

    private static final Logger log = LoggerFactory.getLogger(MediaStorageService.class);
    private static final Pattern SAFE_OBJECT_KEY = Pattern.compile("^[a-zA-Z0-9._-]+(?:/[a-zA-Z0-9._-]+)*$");

    private final String provider;
    private final String uploadDir;
    private final R2S3Client r2Client;

    @Autowired
    public MediaStorageService(
            @Value("${app.storage.provider:local}") String provider,
            @Value("${app.upload.dir:uploads}") String uploadDir,
            @Value("${app.storage.r2.endpoint:}") String r2Endpoint,
            @Value("${app.storage.r2.bucket:}") String r2Bucket,
            @Value("${app.storage.r2.access-key:}") String r2AccessKey,
            @Value("${app.storage.r2.secret-key:}") String r2SecretKey,
            @Value("${app.storage.r2.region:auto}") String r2Region) {
        this.provider = normalizeProvider(provider);
        this.uploadDir = (uploadDir == null || uploadDir.isBlank()) ? "uploads" : uploadDir.trim();

        if ("r2".equals(this.provider)) {
            validateR2Settings(r2Endpoint, r2Bucket, r2AccessKey, r2SecretKey);
            this.r2Client = new R2S3Client(r2Endpoint, r2Bucket, r2AccessKey, r2SecretKey, r2Region);
        } else {
            this.r2Client = null;
        }
    }

    MediaStorageService(String uploadDir, R2S3Client r2Client) {
        this.provider = r2Client != null ? "r2" : "local";
        this.uploadDir = (uploadDir == null || uploadDir.isBlank()) ? "uploads" : uploadDir.trim();
        this.r2Client = r2Client;
    }

    @PostConstruct
    void logConfiguration() {
        log.info("[WP-F STORAGE] Active runtime upload storage provider: {}", provider);
    }

    public String getProvider() {
        return provider;
    }

    public boolean isR2Enabled() {
        return "r2".equals(provider) && r2Client != null;
    }

    public void store(String objectKey, byte[] content, String contentType) throws IOException {
        String safeKey = validateObjectKey(objectKey);
        byte[] payload = content != null ? content : new byte[0];

        if (isR2Enabled()) {
            r2Client.putObject(safeKey, payload, contentType);
            return;
        }

        Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path targetPath = baseDir.resolve(safeKey).normalize();
        if (!targetPath.startsWith(baseDir)) {
            throw new IllegalArgumentException("Invalid local storage path");
        }
        Files.createDirectories(targetPath.getParent());
        try (ByteArrayInputStream in = new ByteArrayInputStream(payload)) {
            Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public Optional<Resource> loadResource(String objectKey) throws IOException {
        String safeKey = validateObjectKey(objectKey);

        if (isR2Enabled()) {
            return r2Client.getObject(safeKey).map(ByteArrayResource::new);
        }

        Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path filePath = baseDir.resolve(safeKey).normalize();
        if (!filePath.startsWith(baseDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            return Optional.empty();
        }
        return Optional.of(new FileSystemResource(filePath));
    }

    public void deleteQuietly(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            String safeKey = validateObjectKey(objectKey);
            if (isR2Enabled()) {
                r2Client.deleteObject(safeKey);
                return;
            }
            Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path targetPath = baseDir.resolve(safeKey).normalize();
            if (targetPath.startsWith(baseDir)) {
                Files.deleteIfExists(targetPath);
            }
        } catch (Exception ex) {
            log.warn("[WP-F STORAGE] Failed to delete runtime object cleanly ({}).", ex.getClass().getSimpleName());
        }
    }

    public static String validateObjectKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalArgumentException("Storage object key cannot be blank.");
        }
        String trimmed = rawKey.trim();
        if (trimmed.startsWith("/") || trimmed.contains("..") || trimmed.contains("\\")
                || !SAFE_OBJECT_KEY.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Invalid storage object key.");
        }
        return trimmed;
    }

    private static String normalizeProvider(String raw) {
        if (raw == null || raw.isBlank()) {
            return "local";
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!"local".equals(normalized) && !"r2".equals(normalized)) {
            throw new IllegalStateException("Unsupported STORAGE_PROVIDER '" + normalized + "' (allowed: local, r2).");
        }
        return normalized;
    }

    private static void validateR2Settings(String endpoint, String bucket, String accessKey, String secretKey) {
        if (isBlank(endpoint) || isBlank(bucket) || isBlank(accessKey) || isBlank(secretKey)) {
            throw new IllegalStateException(
                    "STORAGE_PROVIDER=r2 requires R2_ENDPOINT, R2_BUCKET, R2_ACCESS_KEY, and R2_SECRET_KEY.");
        }
        String lower = endpoint.trim().toLowerCase(Locale.ROOT);
        if (!lower.startsWith("https://")) {
            throw new IllegalStateException("R2_ENDPOINT must start with https://.");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
