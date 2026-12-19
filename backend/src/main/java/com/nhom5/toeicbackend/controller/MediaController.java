package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.MediaAssetDAO;
import com.nhom5.toeicbackend.dao.SpeakingSubmissionDAO;
import com.nhom5.toeicbackend.model.MediaAsset;
import com.nhom5.toeicbackend.model.SpeakingSubmission;
import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.MediaStorageService;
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

import java.io.IOException;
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

    @Autowired(required = false)
    private MediaStorageService mediaStorageService;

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

        String objectKey = "speaking-recordings/" + fileName;
        Optional<Resource> resourceOpt = loadStoredResource(objectKey, Paths.get(uploadDir, "speaking-recordings", fileName));
        if (resourceOpt.isEmpty()) {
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

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .body(resourceOpt.get());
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
        String objectKey = "toeic-media/" + subFolder + "/" + fileName;
        Optional<Resource> resourceOpt = loadStoredResource(objectKey, Paths.get(uploadDir, "toeic-media", subFolder, fileName));
        if (resourceOpt.isEmpty()) {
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
                .body(resourceOpt.get());
    }

    private Optional<Resource> loadStoredResource(String objectKey, Path fallbackLocalPath) {
        if (mediaStorageService != null) {
            try {
                return mediaStorageService.loadResource(objectKey);
            } catch (IOException ex) {
                return Optional.empty();
            }
        }
        Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path normalized = fallbackLocalPath.toAbsolutePath().normalize();
        if (!normalized.startsWith(baseDir) || !Files.exists(normalized) || !Files.isRegularFile(normalized)) {
            return Optional.empty();
        }
        return Optional.of(new FileSystemResource(normalized));
    }
}
