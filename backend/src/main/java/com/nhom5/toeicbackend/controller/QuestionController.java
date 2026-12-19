package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.LevelDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.dao.TopicDAO;
import com.nhom5.toeicbackend.dto.AdminQuestionDto;
import com.nhom5.toeicbackend.dto.LearnerQuestionDto;
import com.nhom5.toeicbackend.dto.QuestionDtoMapper;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.nhom5.toeicbackend.model.Part;
import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.model.Stimulus;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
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

@RestController
@RequestMapping("/api/questions")
public class QuestionController {

    private static final Set<String> VALID_ANSWERS = Set.of("A", "B", "C", "D");
    private static final Set<String> VALID_PART2_ANSWERS = Set.of("A", "B", "C");
    private static final Set<String> VALID_QUESTION_TYPES = Set.of("MCQ", "SPEAKING", "WRITING");

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired
    private ExamDAO examDAO;

    @Autowired(required = false)
    private PartDAO partDAO;

    @Autowired(required = false)
    private TopicDAO topicDAO;

    @Autowired(required = false)
    private LevelDAO levelDAO;

    @Autowired(required = false)
    private StimulusDAO stimulusDAO;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Danh sách câu hỏi công khai (LearnerQuestionDto) hoặc AdminQuestionDto nếu đã xác thực ADMIN",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = LearnerQuestionDto.class)))
    )
    public List<?> getAll(
            @RequestParam(required = false) String part,
            @RequestParam(required = false) Integer topicId,
            @RequestParam(required = false) Integer levelId,
            HttpServletRequest request) {
        boolean isAdmin = sessionAuthService != null
                ? sessionAuthService.isAdmin(request)
                : AuthSessionHelper.isAdmin(request);
        if (isAdmin) {
            boolean hasFilter = (part != null && !part.isBlank()) || topicId != null || levelId != null;
            List<Question> questions = hasFilter
                    ? questionDAO.findByFilters(part, topicId, levelId)
                    : questionDAO.getAllQuestions();
            return questions.stream()
                    .map(QuestionDtoMapper::toAdminDto)
                    .toList();
        }
        return questionDAO.findPublicBankByFilters(part, topicId, levelId).stream()
                .map(QuestionDtoMapper::toLearnerDto)
                .toList();
    }

    @GetMapping("/{id}")
    @ApiResponse(
            responseCode = "200",
            description = "Chi tiết 1 câu hỏi công khai (LearnerQuestionDto) hoặc AdminQuestionDto nếu là ADMIN",
            content = @Content(schema = @Schema(implementation = LearnerQuestionDto.class))
    )
    public ResponseEntity<?> getById(@PathVariable int id, HttpServletRequest request) {
        boolean isAdmin = sessionAuthService != null
                ? sessionAuthService.isAdmin(request)
                : AuthSessionHelper.isAdmin(request);
        if (isAdmin) {
            Question q = questionDAO.getQuestionById(id);
            if (q == null) {
                return jsonResponse(HttpStatus.NOT_FOUND, false, "Không tìm thấy câu hỏi có id = " + id);
            }
            return ResponseEntity.ok(QuestionDtoMapper.toAdminDto(q));
        }
        Optional<Question> publicOpt = questionDAO.findPublicQuestionById(id);
        if (publicOpt.isEmpty()) {
            return jsonResponse(HttpStatus.NOT_FOUND, false, "Không tìm thấy câu hỏi có id = " + id);
        }
        return ResponseEntity.ok(QuestionDtoMapper.toLearnerDto(publicOpt.get()));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> add(@RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null) {
            return jsonResponse(HttpStatus.BAD_REQUEST, false, "Dữ liệu câu hỏi không được trống");
        }
        Question q = new Question();
        ValidationResult validation = populateAndValidate(q, payload, null);
        if (validation.errorStatus() != null) {
            return jsonResponse(validation.errorStatus(), false, validation.errorMessage());
        }
        try {
            Question created = questionDAO.addQuestionFull(q, q.getExamId());
            Question enriched = created.getId() != null ? questionDAO.getQuestionById(created.getId()) : created;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", "Thêm thành công");
            body.put("id", created.getId());
            if (enriched != null) {
                body.put("question", QuestionDtoMapper.toAdminDto(enriched));
            }
            return ResponseEntity.ok(body);
        } catch (DataIntegrityViolationException ex) {
            return jsonResponse(HttpStatus.CONFLICT, false, "Mã câu hỏi đã tồn tại hoặc tham chiếu không hợp lệ.");
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(
            @PathVariable int id,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (id < 1) {
            return jsonResponse(HttpStatus.BAD_REQUEST, false, "ID câu hỏi không hợp lệ.");
        }
        Optional<Question> existingOpt = questionDAO.findRawById(id);
        if (existingOpt.isEmpty()) {
            return jsonResponse(HttpStatus.NOT_FOUND, false, "Không tìm thấy câu hỏi có id = " + id);
        }
        if (payload == null) {
            return jsonResponse(HttpStatus.BAD_REQUEST, false, "Dữ liệu cập nhật câu hỏi không được trống.");
        }
        Question existing = existingOpt.get();
        Question merged = copyQuestion(existing);
        boolean updateExamLink = payload.containsKey("examId") && payload.get("examId") != null
                && !String.valueOf(payload.get("examId")).isBlank();

        ValidationResult validation = populateAndValidate(merged, payload, existing);
        if (validation.errorStatus() != null) {
            return jsonResponse(validation.errorStatus(), false, validation.errorMessage());
        }
        merged.setId(id);
        try {
            boolean updated = questionDAO.updateQuestionFull(merged, updateExamLink);
            if (!updated) {
                return jsonResponse(HttpStatus.INTERNAL_SERVER_ERROR, false, "Cập nhật thất bại");
            }
            Question enriched = questionDAO.getQuestionById(id);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", "Cập nhật thành công");
            if (enriched != null) {
                body.put("question", QuestionDtoMapper.toAdminDto(enriched));
            }
            return ResponseEntity.ok(body);
        } catch (DataIntegrityViolationException ex) {
            return jsonResponse(HttpStatus.CONFLICT, false, "Mã câu hỏi đã tồn tại hoặc dữ liệu xung đột.");
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable int id) {
        if (id < 1) {
            return jsonResponse(HttpStatus.BAD_REQUEST, false, "ID câu hỏi không hợp lệ.");
        }
        if (questionDAO.getQuestionById(id) == null) {
            return jsonResponse(HttpStatus.NOT_FOUND, false, "Không tìm thấy câu hỏi có id = " + id);
        }
        if (questionDAO.hasExamResults(id)) {
            return jsonResponse(HttpStatus.CONFLICT, false,
                    "Không thể xóa câu hỏi đã gắn với lịch sử làm bài của học viên.");
        }
        if (questionDAO.isLinkedToAnyExam(id)) {
            return jsonResponse(HttpStatus.CONFLICT, false,
                    "Không thể xóa câu hỏi đang được gắn trong đề thi (exams_questions). Vui lòng gỡ câu hỏi khỏi đề thi trước khi xóa.");
        }
        return questionDAO.deleteQuestion(id)
                ? jsonResponse(HttpStatus.OK, true, "Xóa thành công")
                : jsonResponse(HttpStatus.INTERNAL_SERVER_ERROR, false, "Xóa thất bại");
    }

    @DeleteMapping("/{id}/exams/{examId}")
    public ResponseEntity<Map<String, Object>> unlinkQuestionFromExam(
            @PathVariable("id") int id,
            @PathVariable("examId") int examId) {
        if (id < 1 || examId < 1) {
            return jsonResponse(HttpStatus.BAD_REQUEST, false, "ID câu hỏi hoặc đề thi không hợp lệ.");
        }
        if (questionDAO.getQuestionById(id) == null) {
            return jsonResponse(HttpStatus.NOT_FOUND, false, "Không tìm thấy câu hỏi có id = " + id);
        }
        if (examDAO.findById(examId).isEmpty()) {
            return jsonResponse(HttpStatus.NOT_FOUND, false, "Không tìm thấy đề thi có id = " + examId);
        }
        if (jdbcTemplate != null) {
            Integer linkCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ? AND question_id = ?",
                    Integer.class, examId, id
            );
            if (linkCount == null || linkCount == 0) {
                return jsonResponse(HttpStatus.NOT_FOUND, false, "Câu hỏi chưa được gắn vào đề thi này.");
            }
        }
        if (!questionDAO.unlinkFromUnusedExam(id, examId)) {
            return jsonResponse(HttpStatus.CONFLICT, false,
                    "Không thể gỡ câu hỏi khỏi đề thi đã có lịch sử làm bài của học viên.");
        }
        return jsonResponse(HttpStatus.OK, true, "Đã gỡ câu hỏi khỏi đề thi thành công.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch() {
        return jsonResponse(HttpStatus.BAD_REQUEST, false, "Tham số ID câu hỏi không hợp lệ.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidJson() {
        return jsonResponse(HttpStatus.BAD_REQUEST, false, "Dữ liệu JSON câu hỏi không hợp lệ.");
    }

    private ValidationResult populateAndValidate(Question q, Map<String, Object> body, Question existing) {
        boolean isUpdate = existing != null;

        // 1. Exam ID (tùy chọn ở WP-6.3 Question Bank)
        if (body.containsKey("examId")) {
            Object rawExamId = body.get("examId");
            if (rawExamId == null || String.valueOf(rawExamId).isBlank()) {
                q.setExamId(null);
            } else {
                Integer examId = parsePositiveInt(rawExamId);
                if (examId == null) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "examId không hợp lệ.");
                }
                if (examDAO.findById(examId).isEmpty()) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Không tìm thấy đề thi có id = " + examId);
                }
                q.setExamId(examId);
            }
        } else if (!isUpdate) {
            q.setExamId(null);
        } else {
            q.setExamId(null); // Không đụng tới exams_questions khi edit không gửi examId
        }

        // 2. Question Code (tùy chọn cho legacy caller, nhưng phải duy nhất nếu cung cấp)
        if (body.containsKey("questionCode")) {
            Object rawCode = body.get("questionCode");
            if (rawCode == null) {
                q.setQuestionCode(null);
            } else {
                String code = String.valueOf(rawCode).trim();
                if (code.isEmpty()) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Mã câu hỏi (questionCode) không được để trống.");
                }
                if (code.length() > 100) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Mã câu hỏi tối đa 100 ký tự.");
                }
                Optional<Question> dup = questionDAO.findByQuestionCode(code);
                if (dup.isPresent() && (!isUpdate || !dup.get().getId().equals(existing.getId()))) {
                    return ValidationResult.fail(HttpStatus.CONFLICT, "Mã câu hỏi \"" + code + "\" đã tồn tại.");
                }
                q.setQuestionCode(code);
            }
        }

        // 3. Content
        if (body.containsKey("content")) {
            q.setContent(trimOrNull(body.get("content")));
        }
        if (isBlank(q.getContent())) {
            return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Nội dung câu hỏi không được để trống");
        }
        q.setContent(q.getContent().trim());

        // 4. Part & Skill mapping validation
        Integer requestedPartId = q.getPartId();
        boolean partIdProvided = body.containsKey("partId");
        boolean partCodeProvided = body.containsKey("part");
        if (partIdProvided) {
            Object rawPid = body.get("partId");
            if (rawPid == null || String.valueOf(rawPid).isBlank()) {
                requestedPartId = null;
            } else {
                requestedPartId = parsePositiveInt(rawPid);
                if (requestedPartId == null) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "partId không hợp lệ.");
                }
            }
        }
        String requestedPartCode = partCodeProvided ? trimOrNull(body.get("part")) : q.getPart();

        Part resolvedPart = null;
        if (partDAO != null) {
            if (partIdProvided && requestedPartId != null) {
                resolvedPart = partDAO.findById(requestedPartId).orElse(null);
                if (resolvedPart == null) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Không tìm thấy Part TOEIC có id = " + requestedPartId);
                }
                if (partCodeProvided && requestedPartCode != null
                        && !resolvedPart.getCode().equalsIgnoreCase(requestedPartCode)) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST,
                            "partId và mã Part \"" + requestedPartCode + "\" không khớp nhau.");
                }
            } else if (partCodeProvided && requestedPartCode != null) {
                resolvedPart = partDAO.findByCode(requestedPartCode).orElse(null);
                if (resolvedPart == null) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Part TOEIC \"" + requestedPartCode + "\" không tồn tại.");
                }
            } else if (!isUpdate) {
                resolvedPart = partDAO.findByCode("Part 5").orElse(null);
            } else if (q.getPartId() != null) {
                resolvedPart = partDAO.findById(q.getPartId()).orElse(null);
            } else if (q.getPart() != null) {
                resolvedPart = partDAO.findByCode(q.getPart()).orElse(null);
            }
        }

        if (resolvedPart != null) {
            q.setPartId(resolvedPart.getId());
            q.setPart(resolvedPart.getCode());
        } else {
            String fallbackPart = isBlank(requestedPartCode) ? "Part 5" : requestedPartCode.trim();
            q.setPart(fallbackPart);
        }

        // 5. Question Type vs Part Skill validation
        String expectedTypeByPart = resolveExpectedQuestionType(resolvedPart, q.getPart());
        if (body.containsKey("questionType")) {
            String rawType = trimOrNull(body.get("questionType"));
            if (rawType == null) {
                q.setQuestionType(expectedTypeByPart);
            } else {
                String upperType = rawType.toUpperCase(Locale.ROOT);
                if (!VALID_QUESTION_TYPES.contains(upperType)) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "questionType phải là MCQ, SPEAKING hoặc WRITING.");
                }
                if (!upperType.equals(expectedTypeByPart)) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST,
                            "Part \"" + q.getPart() + "\" yêu cầu dạng câu hỏi " + expectedTypeByPart
                                    + ", không thể gán " + upperType + ".");
                }
                q.setQuestionType(upperType);
            }
        } else if (!isUpdate || partIdProvided || partCodeProvided) {
            q.setQuestionType(expectedTypeByPart);
        }

        // 6. Topic, Level & Stimulus FK + Skill consistency
        if (body.containsKey("topicId")) {
            Object rawTopic = body.get("topicId");
            if (rawTopic == null || String.valueOf(rawTopic).isBlank()) {
                q.setTopicId(null);
            } else {
                Integer topicId = parsePositiveInt(rawTopic);
                if (topicId == null || (topicDAO != null && topicDAO.findById(topicId).isEmpty())) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Chủ đề (topicId) không hợp lệ hoặc không tồn tại.");
                }
                q.setTopicId(topicId);
            }
        }

        if (body.containsKey("levelId")) {
            Object rawLevel = body.get("levelId");
            if (rawLevel == null || String.valueOf(rawLevel).isBlank()) {
                q.setLevelId(null);
            } else {
                Integer levelId = parsePositiveInt(rawLevel);
                if (levelId == null || (levelDAO != null && levelDAO.findById(levelId).isEmpty())) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Mức độ (levelId) không hợp lệ hoặc không tồn tại.");
                }
                q.setLevelId(levelId);
            }
        }

        if (body.containsKey("stimulusId")) {
            Object rawStim = body.get("stimulusId");
            if (rawStim == null || String.valueOf(rawStim).isBlank()) {
                q.setStimulusId(null);
            } else {
                Integer stimId = parsePositiveInt(rawStim);
                if (stimId == null) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "stimulusId không hợp lệ.");
                }
                if (stimulusDAO != null) {
                    Optional<Stimulus> stimOpt = stimulusDAO.findById(stimId);
                    if (stimOpt.isEmpty()) {
                        return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Stimulus có id = " + stimId + " không tồn tại.");
                    }
                    String partSkill = resolvedPart != null ? resolvedPart.getSkill() : inferSkill(q.getPart(), q.getQuestionType());
                    if (partSkill != null && !stimOpt.get().getSkill().equalsIgnoreCase(partSkill)) {
                        return ValidationResult.fail(HttpStatus.BAD_REQUEST,
                                "Stimulus thuộc kỹ năng " + stimOpt.get().getSkill()
                                        + ", không khớp với kỹ năng " + partSkill + " của câu hỏi.");
                    }
                }
                q.setStimulusId(stimId);
            }
        }

        // 7. Numeric metadata fields
        if (body.containsKey("stimulusOrder")) {
            Integer val = parseOptionalNonNegativeOrPositive(body.get("stimulusOrder"), 1);
            if (val != null && val < 1) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "stimulusOrder phải >= 1.");
            }
            if (body.get("stimulusOrder") != null && !String.valueOf(body.get("stimulusOrder")).isBlank() && val == null) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "stimulusOrder phải là số nguyên dương.");
            }
            q.setStimulusOrder(val);
        }
        if (body.containsKey("taskNumber")) {
            Integer val = parseOptionalNonNegativeOrPositive(body.get("taskNumber"), 1);
            if (body.get("taskNumber") != null && !String.valueOf(body.get("taskNumber")).isBlank() && val == null) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "taskNumber phải là số nguyên dương.");
            }
            q.setTaskNumber(val);
        }
        if (body.containsKey("prepSeconds")) {
            Integer val = parseOptionalNonNegativeOrPositive(body.get("prepSeconds"), 0);
            if (body.get("prepSeconds") != null && !String.valueOf(body.get("prepSeconds")).isBlank() && val == null) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "prepSeconds phải là số nguyên >= 0.");
            }
            q.setPrepSeconds(val);
        }
        if (body.containsKey("responseSeconds")) {
            Integer val = parseOptionalNonNegativeOrPositive(body.get("responseSeconds"), 1);
            if (body.get("responseSeconds") != null && !String.valueOf(body.get("responseSeconds")).isBlank() && val == null) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "responseSeconds phải là số nguyên >= 1.");
            }
            q.setResponseSeconds(val);
        }
        if (body.containsKey("playLimit")) {
            Integer val = parseOptionalNonNegativeOrPositive(body.get("playLimit"), 1);
            if (body.get("playLimit") != null && !String.valueOf(body.get("playLimit")).isBlank() && val == null) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "playLimit phải là số nguyên >= 1.");
            }
            q.setPlayLimit(val);
        }

        if (body.containsKey("hideOptionsDuringTest")) {
            q.setHideOptionsDuringTest(Boolean.TRUE.equals(body.get("hideOptionsDuringTest")));
        }
        if (body.containsKey("hideContentDuringTest")) {
            q.setHideContentDuringTest(Boolean.TRUE.equals(body.get("hideContentDuringTest")));
        }

        // 8. Text & Media URL fields
        if (body.containsKey("explanation")) q.setExplanation(trimOrEmpty(body.get("explanation")));
        if (!isUpdate && q.getExplanation() == null) q.setExplanation("");
        if (body.containsKey("passageText")) q.setPassageText(trimOrNull(body.get("passageText")));
        if (body.containsKey("sampleAnswer")) q.setSampleAnswer(trimOrNull(body.get("sampleAnswer")));
        if (body.containsKey("timeNote")) q.setTimeNote(trimOrNull(body.get("timeNote")));
        if (body.containsKey("keywords")) q.setKeywords(trimOrNull(body.get("keywords")));
        if (body.containsKey("transcriptEn")) q.setTranscriptEn(trimOrNull(body.get("transcriptEn")));
        if (body.containsKey("transcriptVi")) q.setTranscriptVi(trimOrNull(body.get("transcriptVi")));
        if (body.containsKey("translationVi")) q.setTranslationVi(trimOrNull(body.get("translationVi")));
        if (body.containsKey("explanationDetail")) q.setExplanationDetail(trimOrNull(body.get("explanationDetail")));
        if (body.containsKey("rubric")) q.setRubric(trimOrNull(body.get("rubric")));

        if (body.containsKey("audioUrl")) {
            String audioUrl = trimOrNull(body.get("audioUrl"));
            if (!isSafeMediaUrl(audioUrl)) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Đường dẫn audioUrl không hợp lệ.");
            }
            q.setAudioUrl(audioUrl);
        }
        if (body.containsKey("imageUrl")) {
            String imageUrl = trimOrNull(body.get("imageUrl"));
            if (!isSafeMediaUrl(imageUrl)) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Đường dẫn imageUrl không hợp lệ.");
            }
            q.setImageUrl(imageUrl);
        }

        // 9. Options & Correct Answer per QuestionType / Part
        if (body.containsKey("optionA")) q.setOptionA(trimOrNull(body.get("optionA")));
        if (body.containsKey("optionB")) q.setOptionB(trimOrNull(body.get("optionB")));
        if (body.containsKey("optionC")) q.setOptionC(trimOrNull(body.get("optionC")));
        if (body.containsKey("optionD")) q.setOptionD(trimOrNull(body.get("optionD")));
        if (body.containsKey("correctAnswer")) q.setCorrectAnswer(trimOrNull(body.get("correctAnswer")));

        String qType = q.getQuestionType();
        if ("SPEAKING".equals(qType) || "WRITING".equals(qType)) {
            String ans = trimOrNull(q.getCorrectAnswer());
            if (ans != null) {
                ans = ans.toUpperCase(Locale.ROOT);
                if (!VALID_ANSWERS.contains(ans)) {
                    return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Đáp án đúng phải là A, B, C hoặc D");
                }
                q.setCorrectAnswer(ans);
            } else {
                q.setCorrectAnswer(null);
            }
            return ValidationResult.ok();
        }

        String lowerPart = q.getPart() != null ? q.getPart().toLowerCase(Locale.ROOT) : "";
        boolean isPart2 = lowerPart.matches("part\\s*2\\b.*");
        if (isPart2) {
            if (isBlank(q.getOptionA()) || isBlank(q.getOptionB()) || isBlank(q.getOptionC())) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Câu hỏi Part 2 cần đủ 3 phương án A, B, C");
            }
            String ans = q.getCorrectAnswer() == null ? "" : q.getCorrectAnswer().trim().toUpperCase(Locale.ROOT);
            if (!VALID_PART2_ANSWERS.contains(ans)) {
                return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Đáp án đúng Part 2 phải là A, B hoặc C");
            }
            q.setOptionA(q.getOptionA().trim());
            q.setOptionB(q.getOptionB().trim());
            q.setOptionC(q.getOptionC().trim());
            q.setOptionD(null);
            q.setCorrectAnswer(ans);
            return ValidationResult.ok();
        }

        if (isBlank(q.getOptionA()) || isBlank(q.getOptionB())
                || isBlank(q.getOptionC()) || isBlank(q.getOptionD())) {
            return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Nội dung câu hỏi và 4 đáp án A, B, C, D không được để trống");
        }
        String ans = q.getCorrectAnswer() == null ? "" : q.getCorrectAnswer().trim().toUpperCase(Locale.ROOT);
        if (!VALID_ANSWERS.contains(ans)) {
            return ValidationResult.fail(HttpStatus.BAD_REQUEST, "Đáp án đúng phải là A, B, C hoặc D");
        }
        q.setOptionA(q.getOptionA().trim());
        q.setOptionB(q.getOptionB().trim());
        q.setOptionC(q.getOptionC().trim());
        q.setOptionD(q.getOptionD().trim());
        q.setCorrectAnswer(ans);
        return ValidationResult.ok();
    }

    private Question copyQuestion(Question src) {
        Question copy = new Question();
        copy.setId(src.getId());
        copy.setExamId(src.getExamId());
        copy.setContent(src.getContent());
        copy.setOptionA(src.getOptionA());
        copy.setOptionB(src.getOptionB());
        copy.setOptionC(src.getOptionC());
        copy.setOptionD(src.getOptionD());
        copy.setCorrectAnswer(src.getCorrectAnswer());
        copy.setExplanation(src.getExplanation());
        copy.setPart(src.getPart());
        copy.setPartId(src.getPartId());
        copy.setQuestionType(src.getQuestionType());
        copy.setPassageText(src.getPassageText());
        copy.setSampleAnswer(src.getSampleAnswer());
        copy.setTimeNote(src.getTimeNote());
        copy.setKeywords(src.getKeywords());
        copy.setAudioUrl(src.getAudioUrl());
        copy.setImageUrl(src.getImageUrl());
        copy.setTopicId(src.getTopicId());
        copy.setLevelId(src.getLevelId());
        copy.setQuestionCode(src.getQuestionCode());
        copy.setStimulusId(src.getStimulusId());
        copy.setStimulusOrder(src.getStimulusOrder());
        copy.setTaskNumber(src.getTaskNumber());
        copy.setPrepSeconds(src.getPrepSeconds());
        copy.setResponseSeconds(src.getResponseSeconds());
        copy.setPlayLimit(src.getPlayLimit());
        copy.setHideOptionsDuringTest(src.getHideOptionsDuringTest());
        copy.setHideContentDuringTest(src.getHideContentDuringTest());
        copy.setTranscriptEn(src.getTranscriptEn());
        copy.setTranscriptVi(src.getTranscriptVi());
        copy.setTranslationVi(src.getTranslationVi());
        copy.setExplanationDetail(src.getExplanationDetail());
        copy.setRubric(src.getRubric());
        return copy;
    }

    private String resolveExpectedQuestionType(Part part, String partCode) {
        if (part != null && part.getSkill() != null) {
            return switch (part.getSkill().toUpperCase(Locale.ROOT)) {
                case "SPEAKING" -> "SPEAKING";
                case "WRITING" -> "WRITING";
                default -> "MCQ";
            };
        }
        String lower = partCode != null ? partCode.toLowerCase(Locale.ROOT) : "";
        if (lower.contains("speaking")) return "SPEAKING";
        if (lower.contains("writing")) return "WRITING";
        return "MCQ";
    }

    private String inferSkill(String partCode, String questionType) {
        if ("SPEAKING".equalsIgnoreCase(questionType)) return "SPEAKING";
        if ("WRITING".equalsIgnoreCase(questionType)) return "WRITING";
        String lower = partCode != null ? partCode.toLowerCase(Locale.ROOT) : "";
        if (lower.matches("part\\s*[1-4]\\b.*")) return "LISTENING";
        return "READING";
    }

    private boolean isSafeMediaUrl(String url) {
        if (url == null) return true;
        String lower = url.toLowerCase(Locale.ROOT);
        if (url.contains("..") || lower.startsWith("javascript:") || lower.startsWith("data:")) {
            return false;
        }
        return url.startsWith("/") || lower.startsWith("http://") || lower.startsWith("https://");
    }

    private Integer parsePositiveInt(Object val) {
        try {
            int n = Integer.parseInt(String.valueOf(val).trim());
            return n > 0 ? n : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer parseOptionalNonNegativeOrPositive(Object val, int minAllowed) {
        if (val == null || String.valueOf(val).isBlank()) {
            return null;
        }
        try {
            int n = Integer.parseInt(String.valueOf(val).trim());
            return n >= minAllowed ? n : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private ResponseEntity<Map<String, Object>> jsonResponse(HttpStatus status, boolean success, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", success);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String trimOrNull(Object value) {
        if (value == null) return null;
        String trimmed = String.valueOf(value).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimOrEmpty(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private record ValidationResult(HttpStatus errorStatus, String errorMessage) {
        static ValidationResult ok() {
            return new ValidationResult(null, null);
        }

        static ValidationResult fail(HttpStatus status, String message) {
            return new ValidationResult(status, message);
        }
    }
}
