package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.ExamDAOImpl;
import com.nhom5.toeicbackend.dao.ExamSectionDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.dto.ExamDetailResponse;
import com.nhom5.toeicbackend.dto.ExamSummaryDto;
import com.nhom5.toeicbackend.dto.LearnerQuestionDto;
import com.nhom5.toeicbackend.dto.LearnerStimulusDto;
import com.nhom5.toeicbackend.dto.QuestionDtoMapper;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.nhom5.toeicbackend.model.Exam;
import com.nhom5.toeicbackend.model.ExamSection;
import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.service.AdminExamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/exams")
public class ExamController {

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private QuestionDAO questionDAO;

    @Autowired(required = false)
    private ExamSectionDAO examSectionDAO;

    @Autowired(required = false)
    private StimulusDAO stimulusDAO;

    @Autowired(required = false)
    private AdminExamService adminExamService;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Danh sách đề thi công khai",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ExamSummaryDto.class)))
    )
    public ResponseEntity<?> getAll(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String skill) {
        boolean paginate = page != null || size != null;
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? 5 : size;
        if (pageNumber < 1 || (paginate && pageSize < 1)) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", false);
            response.put("message", "page phải từ 1 trở lên và size phải lớn hơn 0");
            return ResponseEntity.badRequest().body(response);
        }

        String keyword = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<ExamSummaryDto> exams = new ArrayList<>();
        for (Exam exam : examDAO.findAllPublic()) {
            if (keyword.isEmpty()
                    || containsIgnoreCase(exam.getExamCode(), keyword)
                    || containsIgnoreCase(exam.getTitle(), keyword)
                    || containsIgnoreCase(exam.getDescription(), keyword)) {
                ExamSummaryDto item = toSummaryDto(exam);
                String skillGroup = item.skillGroup();
                if (skill == null || skill.isBlank() || "all".equalsIgnoreCase(skill)
                        || "both".equals(skillGroup) || skill.equalsIgnoreCase(skillGroup)) {
                    exams.add(item);
                }
            }
        }

        int total = exams.size();
        if (paginate) {
            long start = (long) (pageNumber - 1) * pageSize;
            if (start >= exams.size()) {
                return ResponseEntity.ok().header("X-Total-Count", String.valueOf(total)).body(List.of());
            }
            int end = (int) Math.min(start + pageSize, exams.size());
            exams = new ArrayList<>(exams.subList((int) start, end));
        }
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(total)).body(exams);
    }

    @GetMapping("/{id}")
    @ApiResponse(
            responseCode = "200",
            description = "Chi tiết đề thi công khai kèm câu hỏi & stimulus an toàn (ẩn đáp án)",
            content = @Content(schema = @Schema(implementation = ExamDetailResponse.class))
    )
    public ResponseEntity<?> getById(
            @PathVariable int id,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) String parts) {
        Optional<Exam> examOpt = examDAO.findById(id)
                .filter(e -> Boolean.TRUE.equals(e.getIsPublic()));
        if (examOpt.isEmpty()) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", false);
            response.put("message", "Không tìm thấy đề thi có id = " + id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
        Exam exam = examOpt.get();
        ExamSummaryDto summary = toSummaryDto(exam);
        List<String> partFilter = parsePartsCsv(parts);
        boolean hasFilter = (skill != null && !skill.isBlank()) || !partFilter.isEmpty();
        List<Question> rawQuestions = hasFilter
                ? questionDAO.findQuestionsForExamFiltered(id, skill, partFilter, null, null)
                : questionDAO.getCAUHOI(id);

        Set<Integer> stimIds = new LinkedHashSet<>();
        for (Question q : rawQuestions) {
            if (q.getStimulusId() != null) {
                stimIds.add(q.getStimulusId());
            }
        }
        List<LearnerStimulusDto> safeStimuli = (stimulusDAO != null && !stimIds.isEmpty())
                ? stimulusDAO.findByIds(stimIds).stream().map(QuestionDtoMapper::toLearnerStimulusDto).toList()
                : List.of();
        List<LearnerQuestionDto> safeQuestions = rawQuestions.stream()
                .map(QuestionDtoMapper::toLearnerDto)
                .toList();

        return ResponseEntity.ok(new ExamDetailResponse(
                summary.id(),
                summary.examCode(),
                summary.title(),
                summary.description(),
                summary.durationMinutes(),
                summary.isPublic(),
                summary.questionCount(),
                summary.partBreakdown(),
                summary.sections(),
                summary.skillGroup(),
                summary.createdAt(),
                safeStimuli,
                safeQuestions.size(),
                safeQuestions
        ));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Exam exam) {
        String error = validateAndNormalizeExam(exam);
        if (error != null) {
            return errorResponse(HttpStatus.BAD_REQUEST, error);
        }
        if (exam.getExamCode() != null && !exam.getExamCode().isBlank()) {
            String code = exam.getExamCode().trim();
            if (ExamDAOImpl.PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(code)
                    || examDAO.findByExamCode(code).isPresent()) {
                return errorResponse(HttpStatus.CONFLICT, "Mã đề thi \"" + code + "\" đã tồn tại hoặc đang được bảo vệ.");
            }
            exam.setExamCode(code);
        }
        int rows = examDAO.save(exam);
        if (rows <= 0) {
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Thêm đề thi thất bại");
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Thêm đề thi thành công");
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable int id, @RequestBody Exam exam) {
        Optional<Exam> existingOpt = examDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return errorResponse(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi có id = " + id);
        }
        Exam existing = existingOpt.get();
        if (ExamDAOImpl.PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(existing.getExamCode())) {
            return errorResponse(HttpStatus.CONFLICT,
                    "Đề thi chuẩn GoToeic – Mock Test 01 được bảo vệ, không thể chỉnh sửa.");
        }
        String error = validateAndNormalizeExam(exam);
        if (error != null) {
            return errorResponse(HttpStatus.BAD_REQUEST, error);
        }
        if (exam.getExamCode() != null && !exam.getExamCode().isBlank()) {
            String code = exam.getExamCode().trim();
            Optional<Exam> dup = examDAO.findByExamCode(code);
            if (ExamDAOImpl.PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(code)
                    || (dup.isPresent() && !dup.get().getId().equals(id))) {
                return errorResponse(HttpStatus.CONFLICT, "Mã đề thi \"" + code + "\" đã tồn tại.");
            }
            exam.setExamCode(code);
        } else {
            exam.setExamCode(existing.getExamCode());
        }
        boolean resolvedPublic = exam.getIsPublic() != null
                ? exam.getIsPublic()
                : Boolean.TRUE.equals(existing.getIsPublic());
        if (resolvedPublic && !Boolean.TRUE.equals(existing.getIsPublic()) && adminExamService != null) {
            try {
                adminExamService.validatePublishReadiness(id, exam.getExamCode(), exam.getTitle(), exam.getDurationMinutes());
            } catch (AdminExamService.ApiValidationException ex) {
                return errorResponse(ex.getStatus(), ex.getMessage());
            }
        }
        exam.setIsPublic(resolvedPublic);
        exam.setId(id);
        int rows = examDAO.update(exam);
        if (rows <= 0) {
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Cập nhật đề thi thất bại");
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Cập nhật đề thi thành công");
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable int id) {
        Optional<Exam> existingOpt = examDAO.findById(id);
        if (existingOpt.isEmpty()) {
            return errorResponse(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi có id = " + id);
        }
        if (ExamDAOImpl.PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(existingOpt.get().getExamCode())) {
            return errorResponse(HttpStatus.CONFLICT,
                    "Đề thi chuẩn GoToeic – Mock Test 01 được bảo vệ, không thể xóa.");
        }
        if (examDAO.hasDependentSubmissions(id)) {
            return errorResponse(HttpStatus.CONFLICT,
                    "Không thể xóa đề thi đã có lịch sử làm bài. Vui lòng chuyển sang trạng thái ẩn (isPublic = false).");
        }
        int rows = examDAO.deleteWithCleanup(id);
        if (rows <= 0) {
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Xóa đề thi thất bại");
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Xóa đề thi thành công");
        return ResponseEntity.ok(response);
    }

    private List<String> parsePartsCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String token : csv.split(",")) {
            if (!token.isBlank()) {
                out.add(token.trim());
            }
        }
        return out;
    }

    private String validateAndNormalizeExam(Exam exam) {
        if (exam == null || exam.getTitle() == null || exam.getTitle().trim().isEmpty()) {
            return "Tên đề thi không được để trống";
        }
        if (exam.getDurationMinutes() == null || exam.getDurationMinutes() < 1 || exam.getDurationMinutes() > 300) {
            return "Thời gian làm bài phải từ 1 đến 300 phút";
        }
        exam.setTitle(exam.getTitle().trim());
        exam.setDescription(exam.getDescription() == null ? "" : exam.getDescription().trim());
        return null;
    }

    private ResponseEntity<Map<String, Object>> errorResponse(HttpStatus status, String message) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", false);
        response.put("message", message);
        return ResponseEntity.status(status).body(response);
    }

    private ExamSummaryDto toSummaryDto(Exam exam) {
        List<Question> questions = questionDAO.getCAUHOI(exam.getId());
        boolean hasListeningReading = questions.stream().anyMatch(q -> q.getPart() != null
                && q.getPart().toLowerCase(Locale.ROOT).matches(".*(listening|reading|part [1-7]|nghe|đọc).*"));
        boolean hasSpeakingWriting = questions.stream().anyMatch(q -> q.getPart() != null
                && q.getPart().toLowerCase(Locale.ROOT).matches(".*(speaking|writing|nói|viết).*"));

        Map<String, Integer> partBreakdown = new LinkedHashMap<>();
        for (Question q : questions) {
            String p = q.getPart() != null ? q.getPart() : "Other";
            partBreakdown.put(p, partBreakdown.getOrDefault(p, 0) + 1);
        }

        List<ExamSection> sections = examSectionDAO != null ? examSectionDAO.findByExamId(exam.getId()) : List.of();
        String skillGroup = hasListeningReading && hasSpeakingWriting ? "both"
                : hasSpeakingWriting ? "sw" : "lr";

        return new ExamSummaryDto(
                exam.getId(),
                exam.getExamCode(),
                exam.getTitle(),
                exam.getDescription(),
                exam.getDurationMinutes(),
                exam.getIsPublic() == null || exam.getIsPublic(),
                questions.size(),
                partBreakdown,
                sections,
                skillGroup,
                exam.getCreatedAt()
        );
    }

    private boolean containsIgnoreCase(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }
}
