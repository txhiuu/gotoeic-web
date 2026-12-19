package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.ExamDAOImpl;
import com.nhom5.toeicbackend.dao.ExamSectionDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.dto.LearnerStimulusDto;
import com.nhom5.toeicbackend.dto.QuestionDtoMapper;
import com.nhom5.toeicbackend.model.Exam;
import com.nhom5.toeicbackend.model.ExamSection;
import com.nhom5.toeicbackend.model.Part;
import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.model.Stimulus;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AdminExamService {

    public static final Set<String> VALID_SKILLS = Set.of("LISTENING", "READING", "SPEAKING", "WRITING");
    private static final Pattern EXAM_CODE_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{2,80}$");
    private static final Set<String> VALID_ANSWERS = Set.of("A", "B", "C", "D");
    private static final Set<String> VALID_PART2_ANSWERS = Set.of("A", "B", "C");

    public static class ApiValidationException extends RuntimeException {
        private final HttpStatus status;

        public ApiValidationException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }

    private final ExamDAO examDAO;
    private final ExamSectionDAO examSectionDAO;
    private final QuestionDAO questionDAO;
    private final PartDAO partDAO;
    private final StimulusDAO stimulusDAO;
    private final JdbcTemplate jdbcTemplate;

    public AdminExamService(
            ExamDAO examDAO,
            ExamSectionDAO examSectionDAO,
            QuestionDAO questionDAO,
            PartDAO partDAO,
            StimulusDAO stimulusDAO,
            JdbcTemplate jdbcTemplate) {
        this.examDAO = examDAO;
        this.examSectionDAO = examSectionDAO;
        this.questionDAO = questionDAO;
        this.partDAO = partDAO;
        this.stimulusDAO = stimulusDAO;
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isProtectedMockTest01(Exam exam) {
        return exam != null && ExamDAOImpl.PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(exam.getExamCode());
    }

    public Map<String, Object> getAdminExamDetail(int examId) {
        Exam exam = requireExam(examId);
        List<Map<String, Object>> questions = questionDAO.findAdminExamQuestions(examId);
        List<ExamSection> sections = examSectionDAO.findByExamId(examId);
        return buildAdminExamDetailPayload(exam, questions, sections);
    }

    public Map<String, Object> getSafeExamPreview(int examId) {
        Exam exam = requireExam(examId);
        List<Question> rawQuestions = questionDAO.getCAUHOI(examId);
        Set<Integer> stimIds = new LinkedHashSet<>();
        for (Question q : rawQuestions) {
            if (q.getStimulusId() != null) {
                stimIds.add(q.getStimulusId());
            }
        }
        List<LearnerStimulusDto> safeStimuli = (!stimIds.isEmpty())
                ? stimulusDAO.findByIds(stimIds).stream().map(QuestionDtoMapper::toLearnerStimulusDto).toList()
                : List.of();
        List<ExamSection> sections = examSectionDAO.findByExamId(examId);

        Map<String, Integer> partBreakdown = new LinkedHashMap<>();
        Set<String> skills = new LinkedHashSet<>();
        for (Question q : rawQuestions) {
            String partLabel = q.getPart() != null ? q.getPart() : "Other";
            partBreakdown.put(partLabel, partBreakdown.getOrDefault(partLabel, 0) + 1);
            skills.add(resolveQuestionSkill(q));
        }
        for (ExamSection s : sections) {
            if (s.getSkill() != null) {
                skills.add(s.getSkill().toUpperCase(Locale.ROOT));
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", exam.getId());
        out.put("examCode", exam.getExamCode());
        out.put("title", exam.getTitle());
        out.put("description", exam.getDescription());
        out.put("durationMinutes", exam.getDurationMinutes());
        out.put("isPublic", Boolean.TRUE.equals(exam.getIsPublic()));
        out.put("questionCount", rawQuestions.size());
        out.put("sections", sections);
        out.put("partBreakdown", partBreakdown);
        out.put("skills", new ArrayList<>(skills));
        out.put("skillGroup", computeSkillGroup(skills));
        out.put("stimuli", safeStimuli);
        out.put("questions", rawQuestions.stream().map(QuestionDtoMapper::toLearnerDto).toList());
        return out;
    }

    @Transactional
    public Map<String, Object> createExam(Map<String, Object> payload, Integer sessionUserId) {
        if (payload == null) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Dữ liệu đề thi không được để trống.");
        }
        String examCode = validateRequiredExamCode(payload.get("examCode"), null);
        String title = validateRequiredTitle(payload.get("title"));
        String description = payload.get("description") != null ? String.valueOf(payload.get("description")).trim() : "";
        int durationMinutes = validateDuration(payload.containsKey("durationMinutes") ? payload.get("durationMinutes") : 120);
        boolean requestPublish = Boolean.TRUE.equals(payload.get("isPublic"));

        List<ExamSection> sections = List.of();
        if (payload.containsKey("sections") && payload.get("sections") != null) {
            sections = parseAndValidateSections(payload.get("sections"));
        }

        List<Integer> questionIds = List.of();
        if (payload.containsKey("questionIds") && payload.get("questionIds") != null) {
            questionIds = parseQuestionIds(payload.get("questionIds"));
        }

        if (requestPublish) {
            if (questionIds.isEmpty()) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Đề thi mới mặc định ở trạng thái nháp; cần có ít nhất 1 câu hỏi trước khi công khai.");
            }
            validateQuestionIdsForExam(questionIds, sections);
        } else if (!questionIds.isEmpty()) {
            validateQuestionIdsForExam(questionIds, sections);
        }

        Exam exam = new Exam();
        exam.setExamCode(examCode);
        exam.setTitle(title);
        exam.setDescription(description);
        exam.setDurationMinutes(durationMinutes);
        exam.setIsPublic(requestPublish);
        exam.setCreatedBy(sessionUserId);

        Exam saved = examDAO.saveAndReturn(exam);
        if (saved == null || saved.getId() == null) {
            throw new IllegalStateException("Không thể khởi tạo bản ghi đề thi.");
        }

        if (!questionIds.isEmpty()) {
            questionDAO.replaceExamQuestions(saved.getId(), questionIds);
        }
        if (!sections.isEmpty()) {
            examSectionDAO.replaceSections(saved.getId(), sections);
        }

        return getAdminExamDetail(saved.getId());
    }

    @Transactional
    public Map<String, Object> updateExamMetadata(int examId, Map<String, Object> payload) {
        if (payload == null) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Dữ liệu cập nhật đề thi không được để trống.");
        }
        Exam existing = requireModifiableExam(examId);

        String examCode = existing.getExamCode();
        if (payload.containsKey("examCode")) {
            examCode = validateRequiredExamCode(payload.get("examCode"), examId);
        } else if (examCode == null || examCode.isBlank()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Mã đề thi (examCode) không được để trống.");
        }

        String title = payload.containsKey("title")
                ? validateRequiredTitle(payload.get("title"))
                : existing.getTitle();
        String description = payload.containsKey("description")
                ? (payload.get("description") != null ? String.valueOf(payload.get("description")).trim() : "")
                : (existing.getDescription() != null ? existing.getDescription() : "");
        int durationMinutes = payload.containsKey("durationMinutes")
                ? validateDuration(payload.get("durationMinutes"))
                : (existing.getDurationMinutes() != null ? existing.getDurationMinutes() : 120);

        boolean nextPublic = payload.containsKey("isPublic") && payload.get("isPublic") != null
                ? Boolean.TRUE.equals(payload.get("isPublic"))
                : Boolean.TRUE.equals(existing.getIsPublic());

        if (nextPublic && !Boolean.TRUE.equals(existing.getIsPublic())) {
            validatePublishReadiness(examId, examCode, title, durationMinutes);
        } else if (!nextPublic && Boolean.TRUE.equals(existing.getIsPublic())) {
            ensureNoInProgressAttempts(examId);
        }

        Exam updated = new Exam();
        updated.setId(examId);
        updated.setExamCode(examCode);
        updated.setTitle(title);
        updated.setDescription(description);
        updated.setDurationMinutes(durationMinutes);
        updated.setIsPublic(nextPublic);

        examDAO.update(updated);
        return getAdminExamDetail(examId);
    }

    @Transactional
    public Map<String, Object> updateVisibility(int examId, boolean nextPublic) {
        Exam existing = requireModifiableExam(examId);
        if (nextPublic) {
            validatePublishReadiness(
                    examId,
                    existing.getExamCode(),
                    existing.getTitle(),
                    existing.getDurationMinutes()
            );
            examSectionDAO.syncSectionQuestionCounts(examId);
        } else {
            ensureNoInProgressAttempts(examId);
        }
        examDAO.updateVisibility(examId, nextPublic);
        return getAdminExamDetail(examId);
    }

    @Transactional
    public Map<String, Object> replaceSections(int examId, Object rawSections) {
        requireModifiableExam(examId);
        ensureNoHistoricalSubmissions(examId, "thay đổi cấu trúc phần thi (exam_sections)");

        List<ExamSection> parsed = rawSections == null ? List.of() : parseAndValidateSections(rawSections);
        if (!parsed.isEmpty()) {
            Set<String> configuredSkills = new HashSet<>();
            for (ExamSection sec : parsed) {
                configuredSkills.add(sec.getSkill().toUpperCase(Locale.ROOT));
            }
            Map<String, Integer> assignedBySkill = examSectionDAO.countAssignedQuestionsBySkill(examId);
            for (Map.Entry<String, Integer> entry : assignedBySkill.entrySet()) {
                if (entry.getValue() > 0 && !configuredSkills.contains(entry.getKey())) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                            "Đề thi đang có " + entry.getValue() + " câu hỏi thuộc kỹ năng " + entry.getKey()
                                    + ". Vui lòng gỡ câu hỏi hoặc giữ lại phần thi " + entry.getKey() + ".");
                }
            }
        }

        examSectionDAO.replaceSections(examId, parsed);
        return getAdminExamDetail(examId);
    }

    @Transactional
    public Map<String, Object> addQuestionsToExam(int examId, List<Integer> questionIdsToAdd) {
        requireModifiableExam(examId);
        ensureNoHistoricalSubmissions(examId, "thêm câu hỏi mới vào đề thi");

        if (questionIdsToAdd == null || questionIdsToAdd.isEmpty()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Vui lòng chọn ít nhất một câu hỏi để thêm vào đề.");
        }

        List<Integer> existingIds = questionDAO.findExamQuestionIds(examId);
        Set<Integer> existingSet = new HashSet<>(existingIds);
        for (Integer qid : questionIdsToAdd) {
            if (qid == null || qid < 1) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST, "ID câu hỏi không hợp lệ.");
            }
            if (existingSet.contains(qid)) {
                throw new ApiValidationException(HttpStatus.CONFLICT,
                        "Câu hỏi #" + qid + " đã tồn tại trong đề thi này.");
            }
        }

        List<ExamSection> sections = examSectionDAO.findByExamId(examId);
        validateQuestionIdsForExam(questionIdsToAdd, sections);

        questionDAO.appendQuestionsToExam(examId, questionIdsToAdd);
        examSectionDAO.syncSectionQuestionCounts(examId);
        return getAdminExamDetail(examId);
    }

    @Transactional
    public Map<String, Object> removeQuestionFromExam(int examId, int questionId) {
        requireModifiableExam(examId);
        ensureNoHistoricalSubmissions(examId, "gỡ câu hỏi khỏi đề thi");

        if (questionId < 1) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "ID câu hỏi không hợp lệ.");
        }
        boolean removed = questionDAO.removeQuestionFromExamAndReindex(examId, questionId);
        if (!removed) {
            throw new ApiValidationException(HttpStatus.NOT_FOUND, "Câu hỏi #" + questionId + " chưa gắn với đề thi này.");
        }
        examSectionDAO.syncSectionQuestionCounts(examId);
        return getAdminExamDetail(examId);
    }

    @Transactional
    public Map<String, Object> replaceComposition(int examId, List<Integer> orderedQuestionIds) {
        requireModifiableExam(examId);
        ensureNoHistoricalSubmissions(examId, "cập nhật danh sách và thứ tự câu hỏi");

        List<Integer> cleanList = orderedQuestionIds == null ? List.of() : orderedQuestionIds;
        List<ExamSection> sections = examSectionDAO.findByExamId(examId);

        // Nếu đề đã có kết quả -> chặn ở trên. Nếu đang công khai -> không cho lưu rỗng 0 câu
        Exam existing = requireExam(examId);
        if (Boolean.TRUE.equals(existing.getIsPublic()) && cleanList.isEmpty()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Đề thi đang công khai không thể xóa hết toàn bộ câu hỏi.");
        }

        if (!cleanList.isEmpty()) {
            validateQuestionIdsForExam(cleanList, sections);
        }

        questionDAO.replaceExamQuestions(examId, cleanList);
        examSectionDAO.syncSectionQuestionCounts(examId);
        return getAdminExamDetail(examId);
    }

    @Transactional
    public void deleteExamSafely(int examId) {
        requireModifiableExam(examId);
        ensureNoHistoricalSubmissions(examId, "xóa đề thi");
        int deleted = examDAO.deleteWithCleanup(examId);
        if (deleted <= 0) {
            throw new IllegalStateException("Xóa đề thi thất bại.");
        }
    }

    public void validatePublishReadiness(int examId, String examCode, String title, Integer durationMinutes) {
        if (examCode == null || examCode.isBlank()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Đề thi cần có mã đề (examCode) trước khi công khai.");
        }
        if (title == null || title.isBlank()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Đề thi cần có tên đề trước khi công khai.");
        }
        validateDuration(durationMinutes);

        List<Integer> assignedIds = questionDAO.findExamQuestionIds(examId);
        if (assignedIds.isEmpty()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Đề thi chưa có câu hỏi nào. Vui lòng chọn ít nhất 1 câu hỏi trước khi công khai.");
        }

        List<ExamSection> sections = examSectionDAO.findByExamId(examId);
        if (!sections.isEmpty()) {
            Set<String> seenSkills = new HashSet<>();
            Set<Integer> seenOrders = new HashSet<>();
            for (ExamSection sec : sections) {
                String sk = sec.getSkill() != null ? sec.getSkill().toUpperCase(Locale.ROOT) : "";
                if (!VALID_SKILLS.contains(sk) || !seenSkills.add(sk)) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Cấu hình Section kỹ năng không hợp lệ hoặc bị trùng.");
                }
                if (sec.getDurationMinutes() == null || sec.getDurationMinutes() < 1 || sec.getDurationMinutes() > 300) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thời lượng Section " + sk + " phải từ 1 đến 300 phút.");
                }
                if (sec.getSortOrder() == null || sec.getSortOrder() < 0 || !seenOrders.add(sec.getSortOrder())) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thứ tự hiển thị Section không hợp lệ hoặc bị trùng.");
                }
            }
        }

        validateQuestionIdsForExam(assignedIds, sections);
    }

    private void validateQuestionIdsForExam(List<Integer> questionIds, List<ExamSection> sections) {
        Set<Integer> seen = new HashSet<>();
        Set<String> configuredSkills = new HashSet<>();
        for (ExamSection s : sections) {
            if (s.getSkill() != null) {
                configuredSkills.add(s.getSkill().toUpperCase(Locale.ROOT));
            }
        }

        Map<Integer, Part> partById = new HashMap<>();
        Map<String, Part> partByCode = new HashMap<>();
        for (Part p : partDAO.findAll()) {
            partById.put(p.getId(), p);
            if (p.getCode() != null) {
                partByCode.put(p.getCode().trim().toLowerCase(Locale.ROOT), p);
            }
        }

        for (Integer qid : questionIds) {
            if (qid == null || qid < 1) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Danh sách câu hỏi chứa ID không hợp lệ.");
            }
            if (!seen.add(qid)) {
                throw new ApiValidationException(HttpStatus.CONFLICT,
                        "Không thể thêm trùng câu hỏi #" + qid + " trong cùng một đề thi.");
            }
            Optional<Question> qOpt = questionDAO.findRawById(qid);
            if (qOpt.isEmpty()) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Câu hỏi có id = " + qid + " không tồn tại trong ngân hàng câu hỏi.");
            }
            Question q = qOpt.get();
            validateSingleQuestionIntegrity(q, partById, partByCode, configuredSkills);
        }
    }

    private void validateSingleQuestionIntegrity(
            Question q,
            Map<Integer, Part> partById,
            Map<String, Part> partByCode,
            Set<String> configuredSkills) {
        Part part = q.getPartId() != null ? partById.get(q.getPartId()) : null;
        if (part == null && q.getPart() != null) {
            part = partByCode.get(q.getPart().trim().toLowerCase(Locale.ROOT));
        }

        String qType = q.getQuestionType() == null ? "MCQ" : q.getQuestionType().trim().toUpperCase(Locale.ROOT);
        String skill = part != null && part.getSkill() != null
                ? part.getSkill().trim().toUpperCase(Locale.ROOT)
                : resolveQuestionSkill(q);

        if ("SPEAKING".equals(skill) && !"SPEAKING".equals(qType)) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Câu hỏi #" + q.getId() + " thuộc kỹ năng SPEAKING nhưng questionType không hợp lệ (" + qType + ").");
        }
        if ("WRITING".equals(skill) && !"WRITING".equals(qType)) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Câu hỏi #" + q.getId() + " thuộc kỹ năng WRITING nhưng questionType không hợp lệ (" + qType + ").");
        }
        if (("LISTENING".equals(skill) || "READING".equals(skill)) && !"MCQ".equals(qType)) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Câu hỏi #" + q.getId() + " thuộc kỹ năng " + skill + " phải là dạng MCQ.");
        }

        if ("MCQ".equals(qType)) {
            boolean isPart2 = q.getPart() != null && q.getPart().trim().toLowerCase(Locale.ROOT).matches("part\\s*2\\b.*");
            String ans = q.getCorrectAnswer() == null ? "" : q.getCorrectAnswer().trim().toUpperCase(Locale.ROOT);
            if (isPart2) {
                if (isBlank(q.getOptionA()) || isBlank(q.getOptionB()) || isBlank(q.getOptionC()) || !VALID_PART2_ANSWERS.contains(ans)) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                            "Câu hỏi Part 2 #" + q.getId() + " thiếu phương án A/B/C hoặc đáp án đúng hợp lệ.");
                }
            } else {
                if (isBlank(q.getOptionA()) || isBlank(q.getOptionB()) || isBlank(q.getOptionC())
                        || isBlank(q.getOptionD()) || !VALID_ANSWERS.contains(ans)) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                            "Câu hỏi trắc nghiệm #" + q.getId() + " thiếu phương án A/B/C/D hoặc đáp án đúng hợp lệ.");
                }
            }
        }

        if (q.getStimulusId() != null) {
            Optional<Stimulus> stimOpt = stimulusDAO.findById(q.getStimulusId());
            if (stimOpt.isEmpty()) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Stimulus liên kết #" + q.getStimulusId() + " của câu hỏi #" + q.getId() + " không tồn tại.");
            }
            if (!skill.equalsIgnoreCase(stimOpt.get().getSkill())) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Câu hỏi #" + q.getId() + " (" + skill + ") không khớp kỹ năng Stimulus (" + stimOpt.get().getSkill() + ").");
            }
        }

        if (!configuredSkills.isEmpty() && !configuredSkills.contains(skill)) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Câu hỏi #" + q.getId() + " thuộc kỹ năng " + skill + ", chưa có Section tương ứng trong đề thi.");
        }
    }

    private Exam requireExam(int examId) {
        if (examId < 1) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "ID đề thi không hợp lệ.");
        }
        return examDAO.findById(examId).orElseThrow(() ->
                new ApiValidationException(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi có id = " + examId));
    }

    private Exam requireModifiableExam(int examId) {
        Exam exam = requireExam(examId);
        if (isProtectedMockTest01(exam)) {
            throw new ApiValidationException(HttpStatus.CONFLICT,
                    "Đề thi chuẩn GoToeic – Mock Test 01 (GOTOEIC_MOCK_TEST_01) được bảo vệ, không thể chỉnh sửa, đổi trạng thái hoặc xóa.");
        }
        return exam;
    }

    private void ensureNoHistoricalSubmissions(int examId, String actionDescription) {
        if (examDAO.hasDependentSubmissions(examId)) {
            throw new ApiValidationException(HttpStatus.CONFLICT,
                    "Đề thi đã có dữ liệu bài làm hoặc ghi âm/bài viết của học viên, không thể " + actionDescription + ".");
        }
    }

    private void ensureNoInProgressAttempts(int examId) {
        Integer inProgress = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE exam_id = ? AND UPPER(status) = 'IN_PROGRESS'",
                Integer.class,
                examId
        );
        if (inProgress != null && inProgress > 0) {
            throw new ApiValidationException(HttpStatus.CONFLICT,
                    "Đề thi đang có lượt thi ở trạng thái IN_PROGRESS, chưa thể ẩn.");
        }
    }

    private String validateRequiredExamCode(Object rawCode, Integer currentExamId) {
        String code = rawCode != null ? String.valueOf(rawCode).trim() : "";
        if (code.isEmpty()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Mã đề thi (examCode) không được để trống.");
        }
        if (!EXAM_CODE_PATTERN.matcher(code).matches()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                    "Mã đề thi chỉ được chứa chữ, số, dấu gạch dưới (_), gạch nối (-) hoặc dấu chấm (2-80 ký tự).");
        }
        if (ExamDAOImpl.PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(code)) {
            throw new ApiValidationException(HttpStatus.CONFLICT,
                    "Không thể sử dụng mã đề bảo vệ GOTOEIC_MOCK_TEST_01.");
        }
        Optional<Exam> dup = examDAO.findByExamCode(code);
        if (dup.isPresent() && (currentExamId == null || !dup.get().getId().equals(currentExamId))) {
            throw new ApiValidationException(HttpStatus.CONFLICT, "Mã đề thi \"" + code + "\" đã tồn tại.");
        }
        return code;
    }

    private String validateRequiredTitle(Object rawTitle) {
        String title = rawTitle != null ? String.valueOf(rawTitle).trim() : "";
        if (title.isEmpty()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Tên đề thi không được để trống.");
        }
        if (title.length() > 255) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Tên đề thi tối đa 255 ký tự.");
        }
        return title;
    }

    private int validateDuration(Object rawDuration) {
        if (rawDuration == null || String.valueOf(rawDuration).isBlank()) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thời gian làm bài không được để trống.");
        }
        int duration;
        try {
            duration = rawDuration instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(rawDuration).trim());
        } catch (NumberFormatException ex) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thời gian làm bài phải là số nguyên hợp lệ.");
        }
        if (duration < 1 || duration > 300) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thời gian làm bài phải từ 1 đến 300 phút.");
        }
        return duration;
    }

    private List<ExamSection> parseAndValidateSections(Object rawSections) {
        if (!(rawSections instanceof List<?> rawList)) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Danh sách sections phải là một mảng hợp lệ.");
        }
        List<ExamSection> out = new ArrayList<>();
        Set<String> seenSkills = new HashSet<>();
        Set<Integer> seenOrders = new HashSet<>();

        for (int i = 0; i < rawList.size(); i++) {
            Object item = rawList.get(i);
            if (!(item instanceof Map<?, ?> map)) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Mỗi section phải là một đối tượng hợp lệ.");
            }
            Object rawSkill = map.get("skill");
            String skill = rawSkill != null ? String.valueOf(rawSkill).trim().toUpperCase(Locale.ROOT) : "";
            if (!VALID_SKILLS.contains(skill)) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Kỹ năng Section không hợp lệ (chỉ chấp nhận LISTENING, READING, SPEAKING, WRITING).");
            }
            if (!seenSkills.add(skill)) {
                throw new ApiValidationException(HttpStatus.CONFLICT,
                        "Kỹ năng " + skill + " bị trùng lặp trong cấu hình Section của đề thi.");
            }
            Object rawTitle = map.get("title");
            String title = rawTitle != null ? String.valueOf(rawTitle).trim() : "";
            if (title.isEmpty() || title.length() > 255) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Tên Section " + skill + " không được để trống và tối đa 255 ký tự.");
            }
            int duration = validateDuration(map.get("durationMinutes"));

            int sortOrder = i + 1;
            if (map.get("sortOrder") != null && !String.valueOf(map.get("sortOrder")).isBlank()) {
                try {
                    sortOrder = map.get("sortOrder") instanceof Number n
                            ? n.intValue()
                            : Integer.parseInt(String.valueOf(map.get("sortOrder")).trim());
                } catch (NumberFormatException ex) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thứ tự Section phải là số nguyên >= 0.");
                }
            }
            if (sortOrder < 0) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Thứ tự Section phải >= 0.");
            }
            if (!seenOrders.add(sortOrder)) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST,
                        "Thứ tự hiển thị Section (" + sortOrder + ") không được trùng lặp.");
            }

            ExamSection sec = new ExamSection();
            sec.setSkill(skill);
            sec.setTitle(title);
            sec.setDescription(map.get("description") != null ? String.valueOf(map.get("description")).trim() : "");
            sec.setDurationMinutes(duration);
            sec.setSortOrder(sortOrder);
            sec.setQuestionCount(0);
            out.add(sec);
        }
        return out;
    }

    public List<Integer> parseQuestionIds(Object raw) {
        if (!(raw instanceof List<?> rawList)) {
            throw new ApiValidationException(HttpStatus.BAD_REQUEST, "questionIds phải là mảng số nguyên.");
        }
        List<Integer> ids = new ArrayList<>();
        for (Object item : rawList) {
            if (item == null || String.valueOf(item).isBlank()) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST, "Danh sách câu hỏi chứa giá trị rỗng.");
            }
            try {
                int id = item instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(item).trim());
                if (id < 1) {
                    throw new ApiValidationException(HttpStatus.BAD_REQUEST, "ID câu hỏi phải >= 1.");
                }
                ids.add(id);
            } catch (NumberFormatException ex) {
                throw new ApiValidationException(HttpStatus.BAD_REQUEST, "ID câu hỏi không phải số nguyên hợp lệ.");
            }
        }
        return ids;
    }

    private Map<String, Object> buildAdminExamDetailPayload(
            Exam exam,
            List<Map<String, Object>> questions,
            List<ExamSection> sections) {
        Map<String, Integer> partBreakdown = new LinkedHashMap<>();
        Set<String> skills = new LinkedHashSet<>();
        for (Map<String, Object> q : questions) {
            String p = q.get("part") != null ? String.valueOf(q.get("part")) : "Other";
            partBreakdown.put(p, partBreakdown.getOrDefault(p, 0) + 1);
            if (q.get("skill") != null) {
                skills.add(String.valueOf(q.get("skill")).toUpperCase(Locale.ROOT));
            }
        }
        for (ExamSection sec : sections) {
            if (sec.getSkill() != null) {
                skills.add(sec.getSkill().toUpperCase(Locale.ROOT));
            }
        }

        boolean hasResults = examDAO.hasExamResults(exam.getId());
        boolean hasDependent = examDAO.hasDependentSubmissions(exam.getId());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", exam.getId());
        response.put("examCode", exam.getExamCode());
        response.put("title", exam.getTitle());
        response.put("description", exam.getDescription());
        response.put("durationMinutes", exam.getDurationMinutes());
        response.put("isPublic", Boolean.TRUE.equals(exam.getIsPublic()));
        response.put("createdBy", exam.getCreatedBy());
        response.put("createdAt", exam.getCreatedAt());
        response.put("questionCount", questions.size());
        response.put("sections", sections);
        response.put("partBreakdown", partBreakdown);
        response.put("skills", new ArrayList<>(skills));
        response.put("skillGroup", computeSkillGroup(skills));
        response.put("hasResults", hasResults);
        response.put("hasDependentSubmissions", hasDependent);
        response.put("isProtectedMock01", isProtectedMockTest01(exam));
        response.put("questions", questions);
        return response;
    }

    private String resolveQuestionSkill(Question q) {
        if ("SPEAKING".equalsIgnoreCase(q.getQuestionType())) return "SPEAKING";
        if ("WRITING".equalsIgnoreCase(q.getQuestionType())) return "WRITING";
        String lower = q.getPart() != null ? q.getPart().toLowerCase(Locale.ROOT) : "";
        if (lower.matches("part\\s*[1-4]\\b.*")) return "LISTENING";
        return "READING";
    }

    private String computeSkillGroup(Set<String> skills) {
        boolean hasLr = skills.contains("LISTENING") || skills.contains("READING");
        boolean hasSw = skills.contains("SPEAKING") || skills.contains("WRITING");
        if (hasLr && hasSw) return "both";
        if (hasSw) return "sw";
        return "lr";
    }

    private boolean isBlank(String val) {
        return val == null || val.trim().isEmpty();
    }
}
