package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.LevelDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.dao.TopicDAO;
import com.nhom5.toeicbackend.dto.LearnerQuestionDto;
import com.nhom5.toeicbackend.dto.LearnerStimulusDto;
import com.nhom5.toeicbackend.dto.PracticeStartResponse;
import com.nhom5.toeicbackend.dto.QuestionDtoMapper;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.nhom5.toeicbackend.model.Exam;
import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.model.Stimulus;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public class PracticeController {

    @Autowired
    private PartDAO partDAO;

    @Autowired
    private TopicDAO topicDAO;

    @Autowired
    private LevelDAO levelDAO;

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired
    private StimulusDAO stimulusDAO;

    @GetMapping("/api/categories/public")
    public ResponseEntity<Map<String, Object>> getPublicCategories() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("parts", partDAO.findAll());
        body.put("topics", topicDAO.findAll());
        body.put("levels", levelDAO.findAll());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/api/practice/start")
    @ApiResponse(
            responseCode = "200",
            description = "Khởi tạo phiên luyện tập với câu hỏi & stimulus an toàn cho người học",
            content = @Content(schema = @Schema(implementation = PracticeStartResponse.class))
    )
    public ResponseEntity<?> startPractice(
            @RequestBody(required = false) Map<String, Object> req,
            HttpServletRequest httpRequest) {
        if (req == null) {
            req = Collections.emptyMap();
        }

        if (req.containsKey("examId") && req.get("examId") != null && toInt(req.get("examId")) == null) {
            return badPractice("Mã đề thi (examId) không hợp lệ.");
        }
        Integer examId = toInt(req.get("examId"));
        if (examId != null && examId < 1) {
            return badPractice("Mã đề thi (examId) phải lớn hơn 0.");
        }

        String skill = toStr(req.get("skill"));
        if (skill != null && !skill.isBlank()) {
            String upperSkill = skill.trim().toUpperCase(Locale.ROOT);
            if (!Set.of("ALL", "MIXED", "LISTENING", "READING", "SPEAKING", "WRITING").contains(upperSkill)) {
                return badPractice("Kỹ năng luyện tập không hợp lệ.");
            }
        }

        if (req.containsKey("topicId") && req.get("topicId") != null && !String.valueOf(req.get("topicId")).isBlank()
                && toInt(req.get("topicId")) == null) {
            return badPractice("topicId không hợp lệ.");
        }
        Integer topicId = toInt(req.get("topicId"));
        if (topicId != null && (topicId < 1 || topicDAO.findById(topicId).isEmpty())) {
            return badPractice("Chủ đề luyện tập (topicId) không tồn tại.");
        }

        if (req.containsKey("levelId") && req.get("levelId") != null && !String.valueOf(req.get("levelId")).isBlank()
                && toInt(req.get("levelId")) == null) {
            return badPractice("levelId không hợp lệ.");
        }
        Integer levelId = toInt(req.get("levelId"));
        if (levelId != null && (levelId < 1 || levelDAO.findById(levelId).isEmpty())) {
            return badPractice("Trình độ luyện tập (levelId) không tồn tại.");
        }

        if (req.containsKey("limit") && req.get("limit") != null && !String.valueOf(req.get("limit")).isBlank()
                && toInt(req.get("limit")) == null) {
            return badPractice("Giới hạn số câu (limit) không hợp lệ.");
        }
        Integer limit = toInt(req.get("limit"));
        if (limit != null && limit < 0) {
            return badPractice("Giới hạn số câu (limit) không được âm.");
        }

        Boolean timed = req.get("timed") instanceof Boolean b ? b : false;
        Integer durationMinutes = toInt(req.get("durationMinutes"));
        if (durationMinutes != null && durationMinutes < 0) {
            return badPractice("Thời gian luyện tập không được âm.");
        }

        List<String> parts = new ArrayList<>();
        Object partsObj = req.get("parts");
        if (partsObj instanceof Collection<?> col) {
            for (Object item : col) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    parts.add(String.valueOf(item).trim());
                }
            }
        } else if (partsObj instanceof String s && !s.isBlank()) {
            for (String token : s.split(",")) {
                if (!token.isBlank()) {
                    parts.add(token.trim());
                }
            }
        }
        for (String part : parts) {
            if (!isKnownPartName(part)) {
                return badPractice("Part luyện tập không hợp lệ: " + part);
            }
        }

        List<Question> matched;
        String examTitle = "Luyện tập tổng hợp TOEIC";
        if (examId != null) {
            Optional<Exam> examOpt = examDAO.findById(examId);
            if (examOpt.isEmpty() || !Boolean.TRUE.equals(examOpt.get().getIsPublic())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                        "success", false,
                        "message", "Không tìm thấy đề thi công khai có id = " + examId
                ));
            }
            examTitle = examOpt.get().getTitle();
            matched = questionDAO.findQuestionsForExamFiltered(examId, skill, parts, topicId, levelId);
        } else {
            List<Question> all = questionDAO.findPublicBankByFilters(topicId, levelId);
            matched = filterBySkillAndParts(all, skill, parts);
        }

        if (limit != null && limit > 0 && matched.size() > limit) {
            // Giữ nguyên cụm Stimulus khi cắt limit để câu Part 3/4/6/7 không bị đứt đoạn
            matched = sliceRespectingStimulus(matched, limit);
        }

        Set<Integer> stimIds = new LinkedHashSet<>();
        for (Question q : matched) {
            if (q.getStimulusId() != null) {
                stimIds.add(q.getStimulusId());
            }
        }
        List<LearnerStimulusDto> safeStimuli = stimulusDAO.findByIds(stimIds).stream()
                .map(QuestionDtoMapper::toLearnerStimulusDto)
                .toList();

        List<LearnerQuestionDto> safeQuestions = matched.stream()
                .map(QuestionDtoMapper::toLearnerDto)
                .toList();

        String practiceToken = null;
        if (!matched.isEmpty() && examId != null && httpRequest != null) {
            List<Integer> issuedIds = matched.stream().map(Question::getId).toList();
            practiceToken = AuthSessionHelper.storePracticeScope(
                    httpRequest,
                    new AuthSessionHelper.IssuedPracticeScope(
                            examId,
                            skill != null ? skill.trim().toUpperCase(Locale.ROOT) : "",
                            List.copyOf(parts),
                            topicId,
                            levelId,
                            limit != null && limit > 0 ? limit : null,
                            issuedIds
                    )
            );
        }

        int resolvedDuration = Boolean.TRUE.equals(timed)
                ? (durationMinutes != null && durationMinutes > 0 ? durationMinutes : 20)
                : 0;
        Integer resolvedLimit = limit != null && limit > 0 ? limit : null;

        return ResponseEntity.ok(new PracticeStartResponse(
                true,
                "PRACTICE",
                examId,
                examTitle,
                Boolean.TRUE.equals(timed),
                resolvedDuration,
                parts,
                topicId,
                levelId,
                resolvedLimit,
                practiceToken,
                safeQuestions.size(),
                safeStimuli,
                safeQuestions
        ));
    }

    private ResponseEntity<Map<String, Object>> badPractice(String message) {
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", message));
    }

    private boolean isKnownPartName(String part) {
        if (part == null || part.isBlank()) return false;
        String lower = part.trim().toLowerCase(Locale.ROOT);
        return lower.matches("^part\\s*[1-7](?:\\s*[:\\-].*)?$")
                || "speaking".equals(lower)
                || "writing".equals(lower)
                || lower.startsWith("toeic speaking")
                || lower.startsWith("toeic writing");
    }

    private List<Question> filterBySkillAndParts(List<Question> source, String skill, List<String> parts) {
        Set<String> partSet = new HashSet<>();
        for (String p : parts) {
            partSet.add(p.toLowerCase(Locale.ROOT));
        }
        String skillNorm = skill == null ? "" : skill.trim().toUpperCase(Locale.ROOT);
        List<Question> out = new ArrayList<>();
        for (Question q : source) {
            String p = q.getPart() == null ? "" : q.getPart().trim();
            String pLower = p.toLowerCase(Locale.ROOT);
            if (!partSet.isEmpty() && !partSet.contains(pLower)) {
                continue;
            }
            if (!skillNorm.isEmpty() && !"ALL".equals(skillNorm) && !"MIXED".equals(skillNorm)) {
                boolean matchSkill = switch (skillNorm) {
                    case "LISTENING" -> pLower.startsWith("part 1") || pLower.startsWith("part 2") || pLower.startsWith("part 3") || pLower.startsWith("part 4");
                    case "READING" -> pLower.startsWith("part 5") || pLower.startsWith("part 6") || pLower.startsWith("part 7");
                    case "SPEAKING" -> pLower.contains("speaking");
                    case "WRITING" -> pLower.contains("writing");
                    default -> true;
                };
                if (!matchSkill) continue;
            }
            out.add(q);
        }
        return out;
    }

    private List<Question> sliceRespectingStimulus(List<Question> source, int limit) {
        List<Question> result = new ArrayList<>();
        Set<Integer> includedStimuli = new HashSet<>();
        for (Question q : source) {
            if (result.size() < limit) {
                result.add(q);
                if (q.getStimulusId() != null) includedStimuli.add(q.getStimulusId());
            } else if (q.getStimulusId() != null && includedStimuli.contains(q.getStimulusId())) {
                result.add(q);
            } else {
                break;
            }
        }
        return result;
    }

    private Integer toInt(Object v) {
        if (v instanceof Integer i) return i;
        if (v instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return l.intValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Integer.parseInt(s.trim()); } catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    private String toStr(Object v) {
        return v == null ? null : String.valueOf(v).trim();
    }
}
