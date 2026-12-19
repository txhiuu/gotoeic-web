package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dao.LevelDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.TopicDAO;
import com.nhom5.toeicbackend.model.Level;
import com.nhom5.toeicbackend.model.Part;
import com.nhom5.toeicbackend.model.Topic;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * REST Controller Quản lý Danh mục Part, Topic & Level (WP-6.3).
 * Bảo vệ bởi AdminInterceptor tại /api/admin/** và CsrfInterceptor.
 */
@RestController
@RequestMapping("/api/admin")
public class CategoryAdminController {

    private static final Set<String> VALID_SKILLS = Set.of("LISTENING", "READING", "SPEAKING", "WRITING");
    private static final Pattern STANDARD_PART_PATTERN = Pattern.compile("^part\\s*(\\d+)$", Pattern.CASE_INSENSITIVE);

    private final PartDAO partDAO;
    private final TopicDAO topicDAO;
    private final LevelDAO levelDAO;
    private final JdbcTemplate jdbcTemplate;

    public CategoryAdminController(PartDAO partDAO, TopicDAO topicDAO, LevelDAO levelDAO, JdbcTemplate jdbcTemplate) {
        this.partDAO = partDAO;
        this.topicDAO = topicDAO;
        this.levelDAO = levelDAO;
        this.jdbcTemplate = jdbcTemplate;
    }

    // ==================== PARTS ====================

    @GetMapping("/parts")
    public ResponseEntity<Map<String, Object>> listParts() {
        List<Map<String, Object>> items = partDAO.findAllWithUsageCounts();
        return ResponseEntity.ok(Map.of("success", true, "items", items, "total", items.size()));
    }

    @PostMapping("/parts")
    public ResponseEntity<Map<String, Object>> createPart(@RequestBody(required = false) Map<String, Object> body) {
        Part part = new Part();
        String validationError = validateAndPopulatePart(part, body, null);
        if (validationError != null) {
            return error(HttpStatus.BAD_REQUEST, validationError);
        }
        if (partDAO.findByCode(part.getCode()).isPresent()) {
            return error(HttpStatus.CONFLICT, "Mã Part \"" + part.getCode() + "\" đã tồn tại.");
        }
        try {
            Part saved = partDAO.save(part);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("success", true, "message", "Thêm Part TOEIC thành công.", "item", saved));
        } catch (DataIntegrityViolationException ex) {
            return error(HttpStatus.CONFLICT, "Mã Part đã tồn tại.");
        }
    }

    @PutMapping("/parts/{id}")
    public ResponseEntity<Map<String, Object>> updatePart(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> body) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID Part không hợp lệ.");
        }
        Optional<Part> existingOpt = partDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy Part có id = " + id);
        }
        Part existing = existingOpt.get();
        Part updated = new Part();
        updated.setId(id);
        String validationError = validateAndPopulatePart(updated, body, existing);
        if (validationError != null) {
            return error(HttpStatus.BAD_REQUEST, validationError);
        }

        Optional<Part> dup = partDAO.findByCode(updated.getCode());
        if (dup.isPresent() && !dup.get().getId().equals(id)) {
            return error(HttpStatus.CONFLICT, "Mã Part \"" + updated.getCode() + "\" đã được sử dụng.");
        }

        // Bảo vệ tính nhất quán khi Part đã có dữ liệu liên kết
        if (!existing.getSkill().equalsIgnoreCase(updated.getSkill())) {
            Integer conflictingStimuli = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM stimuli WHERE part_id = ? AND UPPER(skill) <> ?",
                    Integer.class, id, updated.getSkill()
            );
            if (conflictingStimuli != null && conflictingStimuli > 0) {
                return error(HttpStatus.CONFLICT,
                        "Không thể đổi kỹ năng của Part đang có Stimulus thuộc kỹ năng " + existing.getSkill() + ".");
            }
            String expectedType = switch (updated.getSkill()) {
                case "SPEAKING" -> "SPEAKING";
                case "WRITING" -> "WRITING";
                default -> "MCQ";
            };
            Integer conflictingQuestions = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM questions WHERE part_id = ? AND UPPER(question_type) <> ?",
                    Integer.class, id, expectedType
            );
            if (conflictingQuestions != null && conflictingQuestions > 0) {
                return error(HttpStatus.CONFLICT,
                        "Không thể đổi kỹ năng của Part đang gắn với câu hỏi dạng khác (" + expectedType + ").");
            }
        }

        partDAO.update(updated, existing.getCode());
        return ResponseEntity.ok(Map.of("success", true, "message", "Cập nhật Part TOEIC thành công.", "item", updated));
    }

    @DeleteMapping("/parts/{id}")
    public ResponseEntity<Map<String, Object>> deletePart(@PathVariable("id") int id) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID Part không hợp lệ.");
        }
        if (partDAO.findById(id).isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy Part có id = " + id);
        }
        if (partDAO.hasReferences(id)) {
            return error(HttpStatus.CONFLICT,
                    "Không thể xóa Part đang được tham chiếu bởi câu hỏi hoặc Stimulus.");
        }
        int rows = partDAO.deleteById(id);
        return rows > 0
                ? ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa Part TOEIC thành công."))
                : error(HttpStatus.INTERNAL_SERVER_ERROR, "Xóa Part thất bại.");
    }

    // ==================== TOPICS ====================

    @GetMapping("/topics")
    public ResponseEntity<Map<String, Object>> listTopics(
            @RequestParam(value = "search", required = false) String search) {
        List<Map<String, Object>> items = topicDAO.findAllWithUsageCounts(search);
        return ResponseEntity.ok(Map.of("success", true, "items", items, "total", items.size()));
    }

    @PostMapping("/topics")
    public ResponseEntity<Map<String, Object>> createTopic(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu chủ đề không được để trống.");
        }
        String name = trimToNull(body.get("name"));
        if (name == null) {
            return error(HttpStatus.BAD_REQUEST, "Tên chủ đề không được để trống.");
        }
        if (name.length() > 255) {
            return error(HttpStatus.BAD_REQUEST, "Tên chủ đề tối đa 255 ký tự.");
        }
        if (topicDAO.findByName(name).isPresent()) {
            return error(HttpStatus.CONFLICT, "Chủ đề \"" + name + "\" đã tồn tại.");
        }
        Topic topic = new Topic(null, name, trimOrEmpty(body.get("description")));
        Topic saved = topicDAO.save(topic);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("success", true, "message", "Thêm chủ đề thành công.", "item", saved));
    }

    @PutMapping("/topics/{id}")
    public ResponseEntity<Map<String, Object>> updateTopic(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> body) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID chủ đề không hợp lệ.");
        }
        Optional<Topic> existingOpt = topicDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy chủ đề có id = " + id);
        }
        if (body == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu cập nhật chủ đề không được để trống.");
        }
        Topic existing = existingOpt.get();
        String name = body.containsKey("name") ? trimToNull(body.get("name")) : existing.getName();
        if (name == null) {
            return error(HttpStatus.BAD_REQUEST, "Tên chủ đề không được để trống.");
        }
        if (name.length() > 255) {
            return error(HttpStatus.BAD_REQUEST, "Tên chủ đề tối đa 255 ký tự.");
        }
        Optional<Topic> dup = topicDAO.findByName(name);
        if (dup.isPresent() && !dup.get().getId().equals(id)) {
            return error(HttpStatus.CONFLICT, "Tên chủ đề \"" + name + "\" đã tồn tại.");
        }
        String description = body.containsKey("description")
                ? trimOrEmpty(body.get("description"))
                : existing.getDescription();
        Topic updated = new Topic(id, name, description);
        topicDAO.update(updated);
        return ResponseEntity.ok(Map.of("success", true, "message", "Cập nhật chủ đề thành công.", "item", updated));
    }

    @DeleteMapping("/topics/{id}")
    public ResponseEntity<Map<String, Object>> deleteTopic(@PathVariable("id") int id) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID chủ đề không hợp lệ.");
        }
        if (topicDAO.findById(id).isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy chủ đề có id = " + id);
        }
        if (topicDAO.hasReferences(id)) {
            return error(HttpStatus.CONFLICT,
                    "Không thể xóa chủ đề đang được sử dụng bởi câu hỏi hoặc lịch sử luyện tập.");
        }
        int rows = topicDAO.deleteById(id);
        return rows > 0
                ? ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa chủ đề thành công."))
                : error(HttpStatus.INTERNAL_SERVER_ERROR, "Xóa chủ đề thất bại.");
    }

    // ==================== LEVELS ====================

    @GetMapping("/levels")
    public ResponseEntity<Map<String, Object>> listLevels() {
        List<Map<String, Object>> items = levelDAO.findAllWithUsageCounts();
        return ResponseEntity.ok(Map.of("success", true, "items", items, "total", items.size()));
    }

    @PostMapping("/levels")
    public ResponseEntity<Map<String, Object>> createLevel(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu mức độ không được để trống.");
        }
        String name = trimToNull(body.get("name"));
        if (name == null) {
            return error(HttpStatus.BAD_REQUEST, "Tên mức độ không được để trống.");
        }
        if (name.length() > 255) {
            return error(HttpStatus.BAD_REQUEST, "Tên mức độ tối đa 255 ký tự.");
        }
        if (levelDAO.findByName(name).isPresent()) {
            return error(HttpStatus.CONFLICT, "Mức độ \"" + name + "\" đã tồn tại.");
        }
        Integer sortOrder = parseNonNegativeInt(body.get("sortOrder"), 0);
        if (sortOrder == null) {
            return error(HttpStatus.BAD_REQUEST, "Thứ tự hiển thị (sortOrder) phải là số nguyên >= 0.");
        }
        Level level = new Level(null, name, trimOrEmpty(body.get("description")), sortOrder);
        Level saved = levelDAO.save(level);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("success", true, "message", "Thêm mức độ thành công.", "item", saved));
    }

    @PutMapping("/levels/{id}")
    public ResponseEntity<Map<String, Object>> updateLevel(
            @PathVariable("id") int id,
            @RequestBody(required = false) Map<String, Object> body) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID mức độ không hợp lệ.");
        }
        Optional<Level> existingOpt = levelDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy mức độ có id = " + id);
        }
        if (body == null) {
            return error(HttpStatus.BAD_REQUEST, "Dữ liệu cập nhật mức độ không được để trống.");
        }
        Level existing = existingOpt.get();
        String name = body.containsKey("name") ? trimToNull(body.get("name")) : existing.getName();
        if (name == null) {
            return error(HttpStatus.BAD_REQUEST, "Tên mức độ không được để trống.");
        }
        if (name.length() > 255) {
            return error(HttpStatus.BAD_REQUEST, "Tên mức độ tối đa 255 ký tự.");
        }
        Optional<Level> dup = levelDAO.findByName(name);
        if (dup.isPresent() && !dup.get().getId().equals(id)) {
            return error(HttpStatus.CONFLICT, "Tên mức độ \"" + name + "\" đã tồn tại.");
        }
        Integer sortOrder = body.containsKey("sortOrder")
                ? parseNonNegativeInt(body.get("sortOrder"), existing.getSortOrder() != null ? existing.getSortOrder() : 0)
                : (existing.getSortOrder() != null ? existing.getSortOrder() : 0);
        if (sortOrder == null) {
            return error(HttpStatus.BAD_REQUEST, "Thứ tự hiển thị (sortOrder) phải là số nguyên >= 0.");
        }
        String description = body.containsKey("description")
                ? trimOrEmpty(body.get("description"))
                : existing.getDescription();
        Level updated = new Level(id, name, description, sortOrder);
        levelDAO.update(updated);
        return ResponseEntity.ok(Map.of("success", true, "message", "Cập nhật mức độ thành công.", "item", updated));
    }

    @DeleteMapping("/levels/{id}")
    public ResponseEntity<Map<String, Object>> deleteLevel(@PathVariable("id") int id) {
        if (id < 1) {
            return error(HttpStatus.BAD_REQUEST, "ID mức độ không hợp lệ.");
        }
        if (levelDAO.findById(id).isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Không tìm thấy mức độ có id = " + id);
        }
        if (levelDAO.hasReferences(id)) {
            return error(HttpStatus.CONFLICT,
                    "Không thể xóa mức độ đang được sử dụng bởi câu hỏi hoặc lịch sử luyện tập.");
        }
        int rows = levelDAO.deleteById(id);
        return rows > 0
                ? ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa mức độ thành công."))
                : error(HttpStatus.INTERNAL_SERVER_ERROR, "Xóa mức độ thất bại.");
    }

    // ==================== VALIDATION HELPERS ====================

    private String validateAndPopulatePart(Part target, Map<String, Object> body, Part existing) {
        if (body == null) {
            return "Dữ liệu Part không được để trống.";
        }
        String code = body.containsKey("code")
                ? trimToNull(body.get("code"))
                : (existing != null ? existing.getCode() : null);
        String name = body.containsKey("name")
                ? trimToNull(body.get("name"))
                : (existing != null ? existing.getName() : null);
        String skillRaw = body.containsKey("skill")
                ? trimToNull(body.get("skill"))
                : (existing != null ? existing.getSkill() : null);

        if (code == null) {
            return "Mã Part (code) không được để trống.";
        }
        if (code.length() > 50) {
            return "Mã Part tối đa 50 ký tự.";
        }
        if (name == null) {
            return "Tên Part không được để trống.";
        }
        if (name.length() > 255) {
            return "Tên Part tối đa 255 ký tự.";
        }
        if (skillRaw == null) {
            return "Vui lòng chọn kỹ năng (LISTENING, READING, SPEAKING, WRITING).";
        }
        String skill = skillRaw.toUpperCase(Locale.ROOT);
        if (!VALID_SKILLS.contains(skill)) {
            return "Kỹ năng không hợp lệ (chỉ chấp nhận LISTENING, READING, SPEAKING hoặc WRITING).";
        }

        String partSkillMismatch = validatePartSkillCoherence(code, skill);
        if (partSkillMismatch != null) {
            return partSkillMismatch;
        }

        Integer defaultCount = body.containsKey("defaultQuestionCount")
                ? parseNonNegativeInt(body.get("defaultQuestionCount"), 0)
                : (existing != null && existing.getDefaultQuestionCount() != null ? existing.getDefaultQuestionCount() : 0);
        if (defaultCount == null) {
            return "Số câu mặc định phải là số nguyên >= 0.";
        }

        Integer sortOrder = body.containsKey("sortOrder")
                ? parseNonNegativeInt(body.get("sortOrder"), 0)
                : (existing != null && existing.getSortOrder() != null ? existing.getSortOrder() : 0);
        if (sortOrder == null) {
            return "Thứ tự hiển thị (sortOrder) phải là số nguyên >= 0.";
        }

        String description = body.containsKey("description")
                ? trimOrEmpty(body.get("description"))
                : (existing != null ? existing.getDescription() : "");

        target.setCode(code);
        target.setName(name);
        target.setSkill(skill);
        target.setDescription(description);
        target.setDefaultQuestionCount(defaultCount);
        target.setSortOrder(sortOrder);
        return null;
    }

    private String validatePartSkillCoherence(String code, String skill) {
        String lowerCode = code.trim().toLowerCase(Locale.ROOT);
        Matcher m = STANDARD_PART_PATTERN.matcher(lowerCode);
        if (m.matches()) {
            int partNum = Integer.parseInt(m.group(1));
            if (partNum >= 1 && partNum <= 4 && !"LISTENING".equals(skill)) {
                return code + " thuộc kỹ năng LISTENING, không thể gán kỹ năng " + skill + ".";
            }
            if (partNum >= 5 && partNum <= 7 && !"READING".equals(skill)) {
                return code + " thuộc kỹ năng READING, không thể gán kỹ năng " + skill + ".";
            }
        }
        if (lowerCode.contains("speaking") && !"SPEAKING".equals(skill)) {
            return code + " thuộc kỹ năng SPEAKING, không thể gán kỹ năng " + skill + ".";
        }
        if (lowerCode.contains("writing") && !"WRITING".equals(skill)) {
            return code + " thuộc kỹ năng WRITING, không thể gán kỹ năng " + skill + ".";
        }
        return null;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch() {
        return error(HttpStatus.BAD_REQUEST, "Tham số ID danh mục không hợp lệ.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidJson() {
        return error(HttpStatus.BAD_REQUEST, "Dữ liệu JSON gửi lên không hợp lệ.");
    }

    private Integer parseNonNegativeInt(Object val, int defaultValue) {
        if (val == null || String.valueOf(val).isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(String.valueOf(val).trim());
            return parsed >= 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String trimToNull(Object value) {
        if (value == null) {
            return null;
        }
        String trimmed = String.valueOf(value).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimOrEmpty(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
