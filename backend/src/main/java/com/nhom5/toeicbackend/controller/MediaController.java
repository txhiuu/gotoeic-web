package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.MediaAssetDAO;
import com.nhom5.toeicbackend.dao.SpeakingSubmissionDAO;
import com.nhom5.toeicbackend.model.MediaAsset;
import com.nhom5.toeicbackend.model.SpeakingSubmission;
import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/media")
public class MediaController {

    private static final Pattern SAFE_FILENAME = Pattern.compile("^[a-zA-Z0-9_.-]+$");

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Autowired
    private SpeakingSubmissionDAO speakingSubmissionDAO;

    @Autowired(required = false)
    private MediaAssetDAO mediaAssetDAO;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @GetMapping("/recordings/{fileName}")
    public ResponseEntity<Resource> streamSpeakingRecording(
            @PathVariable("fileName") String fileName,
            @SessionAttribute(value = "userId", required = false) Integer sessionUserId,
            HttpServletRequest request) {
        boolean isActiveAdmin = false;
        Integer authenticatedUserId = null;
        if (sessionAuthService != null) {
            User activeUser = sessionAuthService.requireActiveUser(request);
            if (activeUser == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            authenticatedUserId = activeUser.getId();
            isActiveAdmin = sessionAuthService.isActiveAdmin(activeUser);
        } else {
            if (sessionUserId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            authenticatedUserId = sessionUserId;
            isActiveAdmin = AuthSessionHelper.isAdmin(request);
        }

        if (fileName == null || !SAFE_FILENAME.matcher(fileName).matches() || fileName.contains("..")) {
            return ResponseEntity.badRequest().build();
        }

        Optional<SpeakingSubmission> subOpt = speakingSubmissionDAO.findByStorageFileName(fileName);
        if (subOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SpeakingSubmission sub = subOpt.get();
        if (!authenticatedUserId.equals(sub.getUserId()) && !isActiveAdmin) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Path baseDir = Paths.get(uploadDir, "speaking-recordings").toAbsolutePath().normalize();
        Path filePath = baseDir.resolve(fileName).normalize();
        if (!filePath.startsWith(baseDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            return ResponseEntity.notFound().build();
        }

        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            if (sub.getMimeType() != null && !sub.getMimeType().isBlank()) {
                mediaType = MediaType.parseMediaType(sub.getMimeType());
            }
        } catch (Exception ignored) {
            mediaType = MediaType.parseMediaType("audio/webm");
        }

        Resource resource = new FileSystemResource(filePath);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .body(resource);
    }

    @GetMapping("/files/{fileName}")
    public ResponseEntity<Resource> serveUploadedMediaAsset(@PathVariable("fileName") String fileName) {
        if (fileName == null || !SAFE_FILENAME.matcher(fileName).matches() || fileName.contains("..")) {
            return ResponseEntity.badRequest().build();
        }
        if (mediaAssetDAO == null) {
            return ResponseEntity.notFound().build();
        }
        Optional<MediaAsset> assetOpt = mediaAssetDAO.findByFilePath("/api/media/files/" + fileName);
        if (assetOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        MediaAsset asset = assetOpt.get();
        String type = asset.getMediaType();
        if (!"IMAGE".equalsIgnoreCase(type) && !"AUDIO".equalsIgnoreCase(type)) {
            return ResponseEntity.notFound().build();
        }

        String subFolder = "IMAGE".equalsIgnoreCase(type) ? "images" : "audio";
        Path baseDir = Paths.get(uploadDir, "toeic-media", subFolder).toAbsolutePath().normalize();
        Path filePath = baseDir.resolve(fileName).normalize();
        if (!filePath.startsWith(baseDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            return ResponseEntity.notFound().build();
        }

        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            if (asset.getMimeType() != null && !asset.getMimeType().isBlank()) {
                mediaType = MediaType.parseMediaType(asset.getMimeType());
            }
        } catch (Exception ignored) {
        }

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                .body(new FileSystemResource(filePath));
    }
}
