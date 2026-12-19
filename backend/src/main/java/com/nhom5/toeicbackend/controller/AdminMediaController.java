package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.MediaAssetDAO;
import com.nhom5.toeicbackend.model.MediaAsset;
import com.nhom5.toeicbackend.service.MediaStorageService;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * REST Controller Quản lý Tài nguyên Media (Hình ảnh & Audio) cho Ngân hàng câu hỏi TOEIC (WP-6.3).
 * Bảo vệ bởi AdminInterceptor (/api/admin/**) và CsrfInterceptor.
 */
@RestController
@RequestMapping("/api/admin/media")
public class AdminMediaController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final long MAX_IMAGE_BYTES = 5L * 1024L * 1024L;
    private static final long MAX_AUDIO_BYTES = 15L * 1024L * 1024L;
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> AUDIO_EXTENSIONS = Set.of("mp3", "wav", "ogg", "m4a", "webm");
    private static final Set<String> ALLOWED_MEDIA_TYPES = Set.of("IMAGE", "AUDIO", "RECORDING");

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private final MediaAssetDAO mediaAssetDAO;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @Autowired(required = false)
    private MediaStorageService mediaStorageService;

    public AdminMediaController(MediaAssetDAO mediaAssetDAO) {
        this.mediaAssetDAO = mediaAssetDAO;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listMediaAssets(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "mediaType", required = false) String mediaType) {

        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            return error(HttpStatus.BAD_REQUEST, "Tham số phân trang không hợp lệ.");
        }
        String normalizedType = null;
        if (mediaType != null && !mediaType.isBlank() && !"ALL".equalsIgnoreCase(mediaType.trim())) {
            normalizedType = mediaType.trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_MEDIA_TYPES.contains(normalizedType)) {
                return error(HttpStatus.BAD_REQUEST, "Loại media không hợp lệ (IMAGE, AUDIO, RECORDING).");
            }
        }

        long totalItems = mediaAssetDAO.countAdminMediaAssets(search, normalizedType);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / size));
        long offset = (long) (page - 1) * size;
        List<Map<String, Object>> items = (offset >= totalItems || totalItems == 0)
                ? List.of()
                : mediaAssetDAO.findAdminMediaAssets(search, normalizedType, size, (int) offset);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("items", items);
        body.put("page", page);
        body.put("size", size);
        body.put("totalItems", totalItems);
        body.put("totalPages", totalPages);
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(totalItems))
                .body(body);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadMedia(
            @RequestParam("file") MultipartFile file,
            @RequestParam("mediaType") String mediaTypeRaw,
            @RequestParam(value = "altText", required = false) String altText,
            @RequestParam(value = "assetCode", required = false) String assetCodeRaw,
            @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds,
            HttpServletRequest request) {

        String mediaType = mediaTypeRaw != null ? mediaTypeRaw.trim().toUpperCase(Locale.ROOT) : "";
        if (!"IMAGE".equals(mediaType) && !"AUDIO".equals(mediaType)) {
            return error(HttpStatus.BAD_REQUEST, "Loại media upload chỉ hỗ trợ IMAGE hoặc AUDIO.");
        }

        ValidatedUpload validated = validateUploadFile(file, mediaType);
        if (validated.errorMessage() != null) {
            return error(HttpStatus.BAD_REQUEST, validated.errorMessage());
        }

        String assetCode = (assetCodeRaw != null && !assetCodeRaw.isBlank())
                ? assetCodeRaw.trim().toUpperCase(Locale.ROOT)
                : (mediaType.equals("IMAGE") ? "IMG_" : "AUD_") + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
        if (assetCode.length() > 100) {
            return error(HttpStatus.BAD_REQUEST, "Mã tài nguyên (assetCode) tối đa 100 ký tự.");
        }
        if (mediaAssetDAO.findByAssetCode(assetCode).isPresent()) {
            return error(HttpStatus.CONFLICT, "Mã tài nguyên media \"" + assetCode + "\" đã tồn tại.");
        }

        String storageFileName = (mediaType.equals("IMAGE") ? "img_" : "aud_")
                + UUID.randomUUID().toString().replace("-", "").substring(0, 16)
                + "." + validated.extension();
        String subFolder = mediaType.equals("IMAGE") ? "images" : "audio";
        String objectKey = "toeic-media/" + subFolder + "/" + storageFileName;

        try {
            storePhysicalFile(objectKey, Paths.get(uploadDir, "toeic-media", subFolder, storageFileName),
                    validated.bytes(), validated.normalizedMime());
        } catch (IOException ex) {
            deleteObjectQuietly(objectKey, Paths.get(uploadDir, "toeic-media", subFolder, storageFileName));
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể ghi tệp media lên máy chủ.");
        }

        try {
            MediaAsset asset = new MediaAsset();
            asset.setAssetCode(assetCode);
            asset.setMediaType(mediaType);
            asset.setFilePath("/api/media/files/" + storageFileName);
            asset.setMimeType(validated.normalizedMime());
            asset.setFileSize(file.getSize());
            asset.setDurationSeconds(durationSeconds != null && durationSeconds >= 0 ? durationSeconds : null);
            asset.setAltText(altText != null && !altText.isBlank() ? altText.trim() : null);
            asset.setUploadedBy(resolveSessionUserId(request));
            MediaAsset saved = mediaAssetDAO.save(asset);

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "success", true,
                    "message", "Tải lên tài nguyên media thành công.",
                    "asset", toAdminAssetMap(saved, 0L)
            ));
        } catch (Exception ex) {
            deleteObjectQuietly(objectKey, Paths.get(uploadDir, "toeic-media", subFolder, storageFileName));
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu thông tin media vào CSDL.");
        }
    }

    @PostMapping(value = "/{id}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<Map<String, Object>> replaceMedia(
            @PathVariable("id") int id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "confirmReplace", required = false, defaultValue = "false") boolean confirmReplace,
            @RequestParam(value = "altText", required = false) String altText,
            @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds) {

        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID media không hợp lệ.");
        }
        if (!confirmReplace) {
            return error(HttpStatus.BAD_REQUEST, "Thao tác thay thế media yêu cầu xác nhận tường minh (confirmReplace=true).");
        }
        Optional<MediaAsset> existingOpt = mediaAssetDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên media có id = " + id);
        }
        MediaAsset existing = existingOpt.get();
        if ("RECORDING".equalsIgnoreCase(existing.getMediaType())) {
            return error(HttpStatus.CONFLICT, "Không thể thay thế tệp ghi âm bài thi của học viên.");
        }
        if (!isManagedUploadPath(existing.getFilePath())) {
            return error(HttpStatus.CONFLICT, "Không thể ghi đè tài nguyên chuẩn tĩnh của bộ đề gốc (Mock Test 01).");
        }

        ValidatedUpload validated = validateUploadFile(file, existing.getMediaType());
        if (validated.errorMessage() != null) {
            return error(HttpStatus.BAD_REQUEST, validated.errorMessage());
        }

        String oldFilePath = existing.getFilePath();
        String prefix = "IMAGE".equalsIgnoreCase(existing.getMediaType()) ? "img_" : "aud_";
        String subFolder = "IMAGE".equalsIgnoreCase(existing.getMediaType()) ? "images" : "audio";
        String newFileName = prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 16) + "." + validated.extension();
        String newFilePath = "/api/media/files/" + newFileName;
        String newObjectKey = "toeic-media/" + subFolder + "/" + newFileName;
        Path newDiskPath = Paths.get(uploadDir, "toeic-media", subFolder, newFileName);

        try {
            storePhysicalFile(newObjectKey, newDiskPath, validated.bytes(), validated.normalizedMime());
        } catch (IOException ex) {
            deleteObjectQuietly(newObjectKey, newDiskPath);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu tệp media thay thế.");
        }

        try {
            existing.setFilePath(newFilePath);
            existing.setMimeType(validated.normalizedMime());
            existing.setFileSize(file.getSize());
            if (durationSeconds != null && durationSeconds >= 0) {
                existing.setDurationSeconds(durationSeconds);
            }
            if (altText != null) {
                existing.setAltText(altText.isBlank() ? null : altText.trim());
            }
            mediaAssetDAO.updateAsset(existing);
            mediaAssetDAO.replaceFilePathReferences(oldFilePath, newFilePath);
        } catch (Exception ex) {
            deleteObjectQuietly(newObjectKey, newDiskPath);
            throw ex;
        }

        if (mediaAssetDAO.countOtherAssetsWithFilePath(id, oldFilePath) == 0) {
            deleteManagedPhysicalFile(oldFilePath, existing.getMediaType());
        }
        long refCount = mediaAssetDAO.countReferences(id, newFilePath);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Đã thay thế tệp media thành công.",
                "asset", toAdminAssetMap(existing, refCount)
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteMedia(@PathVariable("id") int id) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID media không hợp lệ.");
        }
        Optional<MediaAsset> existingOpt = mediaAssetDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên media có id = " + id);
        }
        MediaAsset existing = existingOpt.get();
        if ("RECORDING".equalsIgnoreCase(existing.getMediaType())) {
            return error(HttpStatus.CONFLICT, "Không được xóa tệp ghi âm bài thi của học viên.");
        }
        if (!isManagedUploadPath(existing.getFilePath())) {
            return error(HttpStatus.CONFLICT, "Không được xóa tài nguyên gốc của bộ đề chuẩn (Mock Test 01).");
        }
        long refCount = mediaAssetDAO.countReferences(id, existing.getFilePath());
        if (refCount > 0) {
            return error(HttpStatus.CONFLICT,
                    "Không thể xóa media đang được sử dụng bởi " + refCount + " câu hỏi hoặc Stimulus.");
        }

        int rows = mediaAssetDAO.deleteById(id);
        if (rows > 0) {
            if (mediaAssetDAO.countOtherAssetsWithFilePath(id, existing.getFilePath()) == 0) {
                deleteManagedPhysicalFile(existing.getFilePath(), existing.getMediaType());
            }
            return ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa tài nguyên media thành công."));
        }
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Xóa tài nguyên media thất bại.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch() {
        return error(HttpStatus.BAD_REQUEST, "Tham số media không hợp lệ.");
    }

    private ValidatedUpload validateUploadFile(MultipartFile file, String mediaType) {
        if (file == null || file.isEmpty()) {
            return new ValidatedUpload(null, null, null, "Vui lòng chọn tệp để tải lên (tệp không được rỗng).");
        }
        long maxBytes = "IMAGE".equals(mediaType) ? MAX_IMAGE_BYTES : MAX_AUDIO_BYTES;
        if (file.getSize() > maxBytes) {
            return new ValidatedUpload(null, null, null, "IMAGE".equals(mediaType)
                    ? "Dung lượng ảnh tối đa 5MB."
                    : "Dung lượng audio tối đa 15MB.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "";
        int dot = originalName.lastIndexOf('.');
        String ext = dot >= 0 && dot < originalName.length() - 1
                ? originalName.substring(dot + 1).toLowerCase(Locale.ROOT)
                : "";
        if ("IMAGE".equals(mediaType)) {
            if (!IMAGE_EXTENSIONS.contains(ext)) {
                return new ValidatedUpload(null, null, null, "Định dạng ảnh không hợp lệ (chỉ hỗ trợ .jpg, .jpeg, .png, .webp).");
            }
        } else {
            if (!AUDIO_EXTENSIONS.contains(ext)) {
                return new ValidatedUpload(null, null, null, "Định dạng audio không hợp lệ (chỉ hỗ trợ .mp3, .wav, .ogg, .m4a, .webm).");
            }
        }

        String rawMime = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
        String cleanMime = rawMime.contains(";") ? rawMime.substring(0, rawMime.indexOf(';')).trim() : rawMime;
        if ("IMAGE".equals(mediaType)) {
            if (!cleanMime.startsWith("image/") || cleanMime.contains("svg")) {
                return new ValidatedUpload(null, null, null, "MIME type của ảnh không hợp lệ hoặc không được hỗ trợ.");
            }
        } else {
            if (!cleanMime.startsWith("audio/") && !"video/webm".equals(cleanMime)) {
                return new ValidatedUpload(null, null, null, "MIME type của audio không hợp lệ.");
            }
            if ("video/webm".equals(cleanMime)) {
                cleanMime = "audio/webm";
            }
        }

        byte[] allBytes;
        byte[] headerBytes;
        try {
            allBytes = file.getBytes();
            int len = Math.min(allBytes.length, 16);
            headerBytes = new byte[len];
            System.arraycopy(allBytes, 0, headerBytes, 0, len);
        } catch (IOException ex) {
            return new ValidatedUpload(null, null, null, "Không thể đọc nội dung tệp tải lên.");
        }

        if (!matchesMagicHeader(headerBytes, mediaType, ext)) {
            return new ValidatedUpload(null, null, null,
                    "Nội dung tệp thực tế không khớp với định dạng " + ext.toUpperCase(Locale.ROOT) + ".");
        }

        String resolvedExt = "jpeg".equals(ext) ? "jpg" : ext;
        return new ValidatedUpload(resolvedExt, cleanMime, allBytes, null);
    }

    private boolean matchesMagicHeader(byte[] bytes, String mediaType, String ext) {
        if (bytes == null || bytes.length < 3) {
            return false;
        }
        if ("IMAGE".equals(mediaType)) {
            return switch (ext) {
                case "jpg", "jpeg" -> (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
                case "png" -> bytes.length >= 8
                        && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                        && (bytes[4] & 0xFF) == 0x0D && (bytes[5] & 0xFF) == 0x0A
                        && (bytes[6] & 0xFF) == 0x1A && (bytes[7] & 0xFF) == 0x0A;
                case "webp" -> bytes.length >= 12
                        && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                        && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
                default -> false;
            };
        }
        return switch (ext) {
            case "mp3" -> (bytes[0] == 'I' && bytes[1] == 'D' && bytes[2] == '3')
                    || ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xE0) == 0xE0);
            case "wav" -> bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'A' && bytes[10] == 'V' && bytes[11] == 'E';
            case "ogg" -> bytes.length >= 4
                    && bytes[0] == 'O' && bytes[1] == 'g' && bytes[2] == 'g' && bytes[3] == 'S';
            case "m4a" -> bytes.length >= 8
                    && bytes[4] == 'f' && bytes[5] == 't' && bytes[6] == 'y' && bytes[7] == 'p';
            case "webm" -> bytes.length >= 4
                    && (bytes[0] & 0xFF) == 0x1A && (bytes[1] & 0xFF) == 0x45
                    && (bytes[2] & 0xFF) == 0xDF && (bytes[3] & 0xFF) == 0xA3;
            default -> false;
        };
    }

    private boolean isManagedUploadPath(String filePath) {
        return filePath != null && filePath.startsWith("/api/media/files/");
    }

    private void storePhysicalFile(String objectKey, Path fallbackLocalPath, byte[] bytes, String contentType) throws IOException {
        if (mediaStorageService != null) {
            mediaStorageService.store(objectKey, bytes, contentType);
            return;
        }
        Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = fallbackLocalPath.toAbsolutePath().normalize();
        if (!target.startsWith(baseDir)) {
            throw new IOException("Đường dẫn lưu trữ không hợp lệ.");
        }
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
    }

    private void deleteObjectQuietly(String objectKey, Path fallbackLocalPath) {
        if (mediaStorageService != null) {
            mediaStorageService.deleteQuietly(objectKey);
            return;
        }
        deleteQuietly(fallbackLocalPath);
    }

    private void deleteManagedPhysicalFile(String filePath, String mediaType) {
        if (!isManagedUploadPath(filePath)) {
            return;
        }
        String fileName = filePath.substring("/api/media/files/".length());
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            return;
        }
        String subFolder = "IMAGE".equalsIgnoreCase(mediaType) ? "images" : "audio";
        String objectKey = "toeic-media/" + subFolder + "/" + fileName;
        if (mediaStorageService != null) {
            mediaStorageService.deleteQuietly(objectKey);
            return;
        }
        Path dir = Paths.get(uploadDir, "toeic-media", subFolder).toAbsolutePath().normalize();
        Path resolved = dir.resolve(fileName).normalize();
        if (resolved.startsWith(dir)) {
            deleteQuietly(resolved);
        }
    }

    private void deleteQuietly(Path path) {
        try {
            if (path != null) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
        }
    }

    private Integer resolveSessionUserId(HttpServletRequest request) {
        if (sessionAuthService != null) {
            return sessionAuthService.resolveActiveSessionUserId(request);
        }
        HttpSession session = request != null ? request.getSession(false) : null;
        Object val = session != null ? session.getAttribute(AuthSessionHelper.ATTR_USER_ID) : null;
        return val instanceof Integer id ? id : null;
    }

    private Map<String, Object> toAdminAssetMap(MediaAsset m, long referenceCount) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("assetCode", m.getAssetCode());
        map.put("mediaType", m.getMediaType());
        map.put("filePath", m.getFilePath());
        map.put("mimeType", m.getMimeType());
        map.put("fileSize", m.getFileSize());
        map.put("durationSeconds", m.getDurationSeconds());
        map.put("altText", m.getAltText());
        map.put("uploadedBy", m.getUploadedBy());
        map.put("createdAt", m.getCreatedAt());
        map.put("referenceCount", referenceCount);
        map.put("inUse", referenceCount > 0);
        map.put("isManagedUpload", isManagedUploadPath(m.getFilePath()));
        return map;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }

    private record ValidatedUpload(String extension, String normalizedMime, byte[] bytes, String errorMessage) {
    }
}
