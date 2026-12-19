package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dao.LevelDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.TopicDAO;
import com.nhom5.toeicbackend.dto.AdminQuestionDto;
import com.nhom5.toeicbackend.dto.QuestionDtoMapper;
import com.nhom5.toeicbackend.model.Level;
import com.nhom5.toeicbackend.model.Part;
import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.model.Topic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Các endpoint dành riêng cho Quản trị viên (được bảo vệ bởi AdminInterceptor tại /api/admin/**),
 * cho phép Admin xem đầy đủ câu hỏi, đáp án đúng (correctAnswer) và lời giải chi tiết.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminContentController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> VALID_SKILLS = Set.of("LISTENING", "READING", "SPEAKING", "WRITING");
    private static final Set<String> VALID_TYPES = Set.of("MCQ", "SPEAKING", "WRITING");

    private final QuestionDAO questionDAO;

    @Autowired(required = false)
    private PartDAO partDAO;

    @Autowired(required = false)
    private TopicDAO topicDAO;

    @Autowired(required = false)
    private LevelDAO levelDAO;

    public AdminContentController(QuestionDAO questionDAO) {
        this.questionDAO = questionDAO;
    }

    @GetMapping("/questions")
    public List<AdminQuestionDto> getAllQuestionsForAdmin() {
        return questionDAO.getAllQuestions().stream()
                .map(QuestionDtoMapper::toAdminDto)
                .toList();
    }

    @GetMapping("/questions/paged")
    public ResponseEntity<Map<String, Object>> getQuestionsPagedForAdmin(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "skill", required = false) String skill,
            @RequestParam(value = "part", required = false) String part,
            @RequestParam(value = "topicId", required = false) Integer topicId,
            @RequestParam(value = "levelId", required = false) Integer levelId,
            @RequestParam(value = "questionType", required = false) String questionType) {

        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Tham số phân trang không hợp lệ (page >= 1, 1 <= size <= 100)."
            ));
        }

        String normSkill = null;
        if (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill.trim())) {
            normSkill = skill.trim().toUpperCase(Locale.ROOT);
            if (!VALID_SKILLS.contains(normSkill)) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "Kỹ năng lọc không hợp lệ."
                ));
            }
        }

        String normType = null;
        if (questionType != null && !questionType.isBlank() && !"ALL".equalsIgnoreCase(questionType.trim())) {
            normType = questionType.trim().toUpperCase(Locale.ROOT);
            if (!VALID_TYPES.contains(normType)) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "Loại câu hỏi lọc không hợp lệ."
                ));
            }
        }

        long totalItems = questionDAO.countAdminQuestions(search, normSkill, part, topicId, levelId, normType);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / size));
        long offset = (long) (page - 1) * size;
        List<Map<String, Object>> items = (offset >= totalItems || totalItems == 0)
                ? List.of()
                : questionDAO.findAdminQuestionsPaged(search, normSkill, part, topicId, levelId, normType, size, (int) offset);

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

    @GetMapping("/questions/{id}")
    public ResponseEntity<?> getQuestionByIdForAdmin(@PathVariable int id) {
        Question q = questionDAO.getQuestionById(id);
        if (q == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "message", "Không tìm thấy câu hỏi có id = " + id
            ));
        }
        Question raw = questionDAO.findRawById(id).orElse(null);
        List<Map<String, Object>> linkedExams = questionDAO.findLinkedExams(id);
        boolean hasResults = questionDAO.hasExamResults(id);

        String skill = (partDAO != null && q.getPartId() != null)
                ? partDAO.findById(q.getPartId()).map(Part::getSkill).orElse(null)
                : null;
        String topicName = (topicDAO != null && q.getTopicId() != null)
                ? topicDAO.findById(q.getTopicId()).map(Topic::getName).orElse(null)
                : null;
        String levelName = (levelDAO != null && q.getLevelId() != null)
                ? levelDAO.findById(q.getLevelId()).map(Level::getName).orElse(null)
                : null;

        return ResponseEntity.ok(QuestionDtoMapper.toAdminDetailDto(
                q, raw, linkedExams, hasResults, skill, topicName, levelName
        ));
    }
}
