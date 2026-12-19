package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.dao.LevelDAO;
import com.nhom5.toeicbackend.dao.PartDAO;
import com.nhom5.toeicbackend.dao.QuestionDAO;
import com.nhom5.toeicbackend.dao.StimulusDAO;
import com.nhom5.toeicbackend.dao.TopicDAO;
import com.nhom5.toeicbackend.dto.JsonUtil;
import com.nhom5.toeicbackend.model.Level;
import com.nhom5.toeicbackend.model.Part;
import com.nhom5.toeicbackend.model.Question;
import com.nhom5.toeicbackend.model.Stimulus;
import com.nhom5.toeicbackend.model.Topic;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dịch vụ WP-7.2: Tạo template .xlsx 4 kỹ năng, kiểm tra xác thực file import (Validation Preview không ghi DB),
 * quản lý tệp tạm an toàn và commit theo Transaction toàn vẹn (All-or-Nothing).
 */
@Service
public class AdminExcelImportService {

    public static final long MAX_IMPORT_BYTES = 5L * 1024L * 1024L;
    public static final int MAX_DATA_ROWS = 1000;
    private static final long STAGING_TTL_SECONDS = 1800L;
    private static final Set<String> VALID_SKILLS = Set.of("LISTENING", "READING", "SPEAKING", "WRITING");
    private static final Set<String> VALID_QUESTION_TYPES = Set.of("MCQ", "SPEAKING", "WRITING");
    private static final Set<String> VALID_ANSWERS = Set.of("A", "B", "C", "D");
    private static final Set<String> VALID_PART2_ANSWERS = Set.of("A", "B", "C");
    private static final Set<String> ALLOWED_UPLOAD_MIMES = Set.of(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/octet-stream",
            "application/zip"
    );

    public static final List<String> QUESTION_COLUMNS = List.of(
            "question_code", "skill", "part_code", "question_type", "topic_name", "level_name",
            "stimulus_code", "stimulus_order", "content", "option_a", "option_b", "option_c", "option_d",
            "correct_answer", "explanation", "explanation_detail", "translation_vi",
            "passage_text", "audio_url", "image_url", "transcript_en", "transcript_vi",
            "task_number", "prep_seconds", "response_seconds", "play_limit", "time_note",
            "keywords", "sample_answer", "rubric", "hide_options_during_test", "hide_content_during_test"
    );

    public static final List<String> REQUIRED_QUESTION_COLUMNS = List.of(
            "question_code", "skill", "part_code", "question_type", "content",
            "option_a", "option_b", "option_c", "option_d", "correct_answer"
    );

    public static final List<String> STIMULUS_COLUMNS = List.of(
            "stimulus_code", "skill", "part_code", "stimulus_type", "title", "content_text",
            "translation_vi", "audio_url", "image_url", "transcript_en", "transcript_vi", "documents_json"
    );

    public static final List<String> REQUIRED_STIMULUS_COLUMNS = List.of(
            "stimulus_code", "skill", "stimulus_type", "title", "content_text", "audio_url", "image_url"
    );

    public static class ImportException extends RuntimeException {
        private final HttpStatus status;
        private final List<Map<String, Object>> errors;

        public ImportException(HttpStatus status, String message) {
            this(status, message, List.of());
        }

        public ImportException(HttpStatus status, String message, List<Map<String, Object>> errors) {
            super(message);
            this.status = status;
            this.errors = errors;
        }

        public HttpStatus getStatus() {
            return status;
        }

        public List<Map<String, Object>> getErrors() {
            return errors;
        }
    }

    private record StagedImportBatch(
            String batchToken,
            Integer uploadedByUserId,
            Path tempFilePath,
            Instant expiresAt,
            List<Stimulus> stimuliToInsert,
            List<QuestionToInsert> questionsToInsert,
            int totalQuestionRows,
            int duplicateDbCount,
            int skippedCount
    ) {
    }

    private record QuestionToInsert(
            Question question,
            String stimulusCode,
            int excelRowNumber
    ) {
    }

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private final PartDAO partDAO;
    private final TopicDAO topicDAO;
    private final LevelDAO levelDAO;
    private final StimulusDAO stimulusDAO;
    private final QuestionDAO questionDAO;
    private final JdbcTemplate jdbcTemplate;

    private final ConcurrentHashMap<String, StagedImportBatch> stagedBatches = new ConcurrentHashMap<>();

    public AdminExcelImportService(
            PartDAO partDAO,
            TopicDAO topicDAO,
            LevelDAO levelDAO,
            StimulusDAO stimulusDAO,
            QuestionDAO questionDAO,
            JdbcTemplate jdbcTemplate) {
        this.partDAO = partDAO;
        this.topicDAO = topicDAO;
        this.levelDAO = levelDAO;
        this.stimulusDAO = stimulusDAO;
        this.questionDAO = questionDAO;
        this.jdbcTemplate = jdbcTemplate;
    }

    public byte[] generateTemplateWorkbook() throws IOException {
        List<Part> parts = partDAO.findAll();
        List<Topic> topics = topicDAO.findAll();
        List<Level> levels = levelDAO.findAll();
        List<Map<String, Object>> mediaRows = jdbcTemplate.queryForList(
                "SELECT file_path, media_type, asset_code FROM media_assets WHERE media_type IN ('IMAGE','AUDIO') ORDER BY id DESC"
        );

        String sampleTopic = topics.isEmpty() ? "" : topics.get(0).getName();
        String sampleLevel = levels.isEmpty() ? "" : levels.get(0).getName();

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = SpreadsheetSafetyUtil.createHeaderStyle(wb);

            // 1. Instructions Sheet
            Sheet inst = wb.createSheet("Instructions");
            SpreadsheetSafetyUtil.writeRow(inst, 0, List.of("Mục", "Hướng dẫn sử dụng Template Import Câu hỏi GoToeic (4 Kỹ năng)"), headerStyle);
            List<List<String>> guideRows = List.of(
                    List.of("1. Cấu trúc Workbook", "Giữ nguyên tên các sheet 'Questions' và 'Stimuli' cùng hàng tiêu đề cột ở dòng 1."),
                    List.of("2. Kỹ năng & Part hợp lệ", "LISTENING: Part 1..Part 4 | READING: Part 5..Part 7 | SPEAKING: Speaking | WRITING: Writing."),
                    List.of("3. Quy tắc MCQ / Part 2", "Part 1,3,4,5,6,7 dùng question_type=MCQ và bắt buộc đủ A, B, C, D + correct_answer (A/B/C/D). Part 2 chỉ dùng A, B, C và BẮT BUỘC ĐỂ TRỐNG option_d."),
                    List.of("4. Quy tắc Speaking / Writing", "Dùng question_type=SPEAKING hoặc WRITING; ĐỂ TRỐNG option_a..option_d và correct_answer. Điền task_number, prep_seconds, response_seconds, keywords, sample_answer, rubric."),
                    List.of("5. Stimulus dùng chung", "Khai báo đoạn đọc/audio dùng chung ở sheet Stimuli rồi điền stimulus_code + stimulus_order ở sheet Questions (cùng skill). Không sửa Stimulus đã có sẵn trong CSDL."),
                    List.of("6. Đường dẫn Media", "Tải ảnh/audio qua mục Stimulus & Media trước, rồi dán đúng đường dẫn từ sheet References (/api/media/files/... hoặc /media/...). Không dùng đường dẫn ổ đĩa nội bộ."),
                    List.of("7. Chống trùng mã & Dữ liệu mẫu", "question_code là bắt buộc và duy nhất (không dùng tiền tố MT01_). Các dòng mẫu bên dưới là dữ liệu giả lập tổng hợp nội bộ GoToeic (không dùng đề ETS bản quyền), có thể sửa/xóa trước khi nhập thật.")
            );
            for (int i = 0; i < guideRows.size(); i++) {
                SpreadsheetSafetyUtil.writeRow(inst, i + 1, guideRows.get(i), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(inst, 2);

            // 2. Questions Sheet (kèm 3 dòng mẫu tổng hợp đại diện L&R, Part 2 và Speaking)
            Sheet qSheet = wb.createSheet("Questions");
            SpreadsheetSafetyUtil.writeRow(qSheet, 0, QUESTION_COLUMNS, headerStyle);
            SpreadsheetSafetyUtil.writeRow(qSheet, 1, List.of(
                    "SAMPLE_SYNTH_P5_01", "READING", "Part 5", "MCQ", sampleTopic, sampleLevel,
                    "", "", "[Synthetic Sample] Our logistics team finalized the delivery schedule _____ the client meeting.",
                    "before", "during", "while", "since",
                    "A", "Cần giới từ chỉ thời gian trước danh từ.", "before + N/NP = trước khi diễn ra sự kiện.",
                    "Đội ngũ hậu cần đã chốt lịch giao hàng trước cuộc họp khách hàng.",
                    "", "", "", "", "",
                    "", "", "", "", "", "", "", "", "FALSE", "FALSE"
            ), null);
            SpreadsheetSafetyUtil.writeRow(qSheet, 2, List.of(
                    "SAMPLE_SYNTH_P2_01", "LISTENING", "Part 2", "MCQ", sampleTopic, sampleLevel,
                    "", "", "[Synthetic Sample] Who will coordinate the orientation workshop next Monday?",
                    "Ms. Tran from Human Resources.", "At nine in Room 204.", "Yes, the brochure is ready.", "",
                    "A", "Câu hỏi Who chọn phương án chỉ người.", "", "Ai sẽ điều phối buổi định hướng thứ Hai tới?",
                    "", "", "", "Who will coordinate the workshop? - Ms. Tran.", "Ai điều phối? - Cô Trần.",
                    "", "", "", "1", "", "", "", "", "TRUE", "TRUE"
            ), null);
            SpreadsheetSafetyUtil.writeRow(qSheet, 3, List.of(
                    "SAMPLE_SYNTH_SPK_01", "SPEAKING", "Speaking", "SPEAKING", sampleTopic, sampleLevel,
                    "", "", "[Synthetic Sample] Describe how digital tools improve collaboration in your office.",
                    "", "", "", "",
                    "", "", "", "",
                    "", "", "", "", "",
                    "11", "30", "60", "", "30s prep / 60s speak",
                    "collaboration, shared documents, real-time",
                    "Digital tools help teams update progress quickly and keep project notes organized.",
                    "Fluency, pronunciation, clear reasons and examples.", "FALSE", "FALSE"
            ), null);
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(qSheet, QUESTION_COLUMNS.size());

            // 3. Stimuli Sheet
            Sheet sSheet = wb.createSheet("Stimuli");
            SpreadsheetSafetyUtil.writeRow(sSheet, 0, STIMULUS_COLUMNS, headerStyle);
            SpreadsheetSafetyUtil.writeRow(sSheet, 1, List.of(
                    "SAMPLE_STIM_READ_01", "READING", "Part 7", "PASSAGE",
                    "[Synthetic Sample] Internal Office Recycling Update",
                    "Starting next month, all meeting rooms will place separate bins for paper and plastics.",
                    "Từ tháng tới, mọi phòng họp sẽ đặt thùng phân loại giấy và nhựa riêng.",
                    "", "", "", "", ""
            ), null);
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(sSheet, STIMULUS_COLUMNS.size());

            // 4. References Sheet
            Sheet refSheet = wb.createSheet("References");
            SpreadsheetSafetyUtil.writeRow(refSheet, 0,
                    List.of("Part Code", "Part Skill", "Topic Name", "Level Name", "Valid Media Path", "Media Type"), headerStyle);
            int maxRefRows = Math.max(Math.max(parts.size(), topics.size()), Math.max(levels.size(), mediaRows.size()));
            for (int i = 0; i < maxRefRows; i++) {
                String pCode = i < parts.size() ? parts.get(i).getCode() : "";
                String pSkill = i < parts.size() ? parts.get(i).getSkill() : "";
                String tName = i < topics.size() ? topics.get(i).getName() : "";
                String lName = i < levels.size() ? levels.get(i).getName() : "";
                String mPath = "";
                String mType = "";
                if (i < mediaRows.size()) {
                    Map<String, Object> m = mediaRows.get(i);
                    mPath = String.valueOf(m.get("FILE_PATH") != null ? m.get("FILE_PATH") : m.get("file_path"));
                    mType = String.valueOf(m.get("MEDIA_TYPE") != null ? m.get("MEDIA_TYPE") : m.get("media_type"));
                }
                SpreadsheetSafetyUtil.writeRow(refSheet, i + 1,
                        List.of(pCode, pSkill, tName, lName, mPath, mType), null);
            }
            SpreadsheetSafetyUtil.autoSizeColumnsSafe(refSheet, 6);

            wb.write(out);
            return out.toByteArray();
        }
    }

    public Map<String, Object> validateAndPreview(
            MultipartFile file,
            String duplicatePolicyRaw,
            Integer adminUserId) {
        cleanupExpiredBatches();

        String duplicatePolicy = normalizeDuplicatePolicy(duplicatePolicyRaw);
        validateUploadedExcelMetadata(file);

        Path tempFile = writeTempUploadFile(file);
        boolean keepTempFile = false;

        try (InputStream is = Files.newInputStream(tempFile);
             Workbook wb = WorkbookFactory.create(is)) {

            Sheet stimSheet = wb.getSheet("Stimuli");
            Sheet qSheet = wb.getSheet("Questions");
            List<Map<String, Object>> errors = new ArrayList<>();

            if (stimSheet == null) {
                errors.add(errItem("Stimuli", 0, "Worksheet", "Thiếu worksheet bắt buộc 'Stimuli'."));
            }
            if (qSheet == null) {
                errors.add(errItem("Questions", 0, "Worksheet", "Thiếu worksheet bắt buộc 'Questions'."));
            }
            if (!errors.isEmpty()) {
                throw new ImportException(HttpStatus.BAD_REQUEST,
                        String.valueOf(errors.get(0).get("message")), errors);
            }

            if (qSheet.getLastRowNum() > MAX_DATA_ROWS || stimSheet.getLastRowNum() > MAX_DATA_ROWS) {
                throw new ImportException(HttpStatus.BAD_REQUEST,
                        "Số dòng dữ liệu mỗi worksheet tối đa " + MAX_DATA_ROWS + " dòng.");
            }

            Map<String, Integer> stimHeader = readHeaderIndexMap(stimSheet);
            Map<String, Integer> qHeader = readHeaderIndexMap(qSheet);
            checkRequiredHeaders("Stimuli", stimHeader, REQUIRED_STIMULUS_COLUMNS, errors);
            checkRequiredHeaders("Questions", qHeader, REQUIRED_QUESTION_COLUMNS, errors);
            if (!errors.isEmpty()) {
                throw new ImportException(HttpStatus.BAD_REQUEST,
                        String.valueOf(errors.get(0).get("message")), errors);
            }

            // Nạp lookup CSDL một lần (tránh N+1 query)
            Map<String, Part> partByCode = new HashMap<>();
            for (Part p : partDAO.findAll()) {
                if (p.getCode() != null) partByCode.put(p.getCode().trim().toLowerCase(Locale.ROOT), p);
            }
            Map<String, Topic> topicByName = new HashMap<>();
            for (Topic t : topicDAO.findAll()) {
                if (t.getName() != null) topicByName.put(t.getName().trim().toLowerCase(Locale.ROOT), t);
            }
            Map<String, Level> levelByName = new HashMap<>();
            for (Level l : levelDAO.findAll()) {
                if (l.getName() != null) levelByName.put(l.getName().trim().toLowerCase(Locale.ROOT), l);
            }
            Set<String> existingQuestionCodes = new HashSet<>(
                    jdbcTemplate.queryForList("SELECT LOWER(question_code) FROM questions WHERE question_code IS NOT NULL", String.class)
            );
            Map<String, String> existingStimuliSkills = new HashMap<>();
            for (Map<String, Object> r : jdbcTemplate.queryForList("SELECT stimulus_code, skill FROM stimuli")) {
                Object sc = r.get("STIMULUS_CODE") != null ? r.get("STIMULUS_CODE") : r.get("stimulus_code");
                Object sk = r.get("SKILL") != null ? r.get("SKILL") : r.get("skill");
                if (sc != null && sk != null) {
                    existingStimuliSkills.put(String.valueOf(sc).trim().toLowerCase(Locale.ROOT),
                            String.valueOf(sk).trim().toUpperCase(Locale.ROOT));
                }
            }
            Set<String> validMediaPaths = new HashSet<>();
            for (String fp : jdbcTemplate.queryForList("SELECT file_path FROM media_assets", String.class)) {
                if (fp != null) validMediaPaths.add(fp.trim());
            }

            DataFormatter fmt = new DataFormatter(Locale.ROOT);

            // Parse & validate Stimuli sheet
            Map<String, Stimulus> fileStimuliByCode = new HashMap<>();
            List<Stimulus> stimuliToInsert = new ArrayList<>();
            List<Map<String, Object>> stimulusPreviews = new ArrayList<>();
            Set<String> seenFileStimCodes = new HashSet<>();

            for (int r = 1; r <= stimSheet.getLastRowNum(); r++) {
                Row row = stimSheet.getRow(r);
                if (isRowBlank(row, stimHeader, fmt)) continue;
                int excelRowNum = r + 1;

                String code = getCellText(row, stimHeader, "stimulus_code", fmt);
                String skillRaw = getCellText(row, stimHeader, "skill", fmt);
                String partCode = getCellText(row, stimHeader, "part_code", fmt);
                String typeRaw = getCellText(row, stimHeader, "stimulus_type", fmt);
                String title = getCellText(row, stimHeader, "title", fmt);
                String contentText = getCellText(row, stimHeader, "content_text", fmt);
                String translationVi = getCellText(row, stimHeader, "translation_vi", fmt);
                String audioUrl = getCellText(row, stimHeader, "audio_url", fmt);
                String imageUrl = getCellText(row, stimHeader, "image_url", fmt);
                String transcriptEn = getCellText(row, stimHeader, "transcript_en", fmt);
                String transcriptVi = getCellText(row, stimHeader, "transcript_vi", fmt);
                String documentsJson = getCellText(row, stimHeader, "documents_json", fmt);

                boolean rowValid = true;
                if (code == null) {
                    errors.add(errItem("Stimuli", excelRowNum, "stimulus_code", "Mã stimulus_code không được trống."));
                    rowValid = false;
                } else {
                    String low = code.toLowerCase(Locale.ROOT);
                    if (code.length() > 100) {
                        errors.add(errItem("Stimuli", excelRowNum, "stimulus_code", "Mã stimulus_code tối đa 100 ký tự."));
                        rowValid = false;
                    } else if (low.startsWith("mt01_")) {
                        errors.add(errItem("Stimuli", excelRowNum, "stimulus_code", "Không được sử dụng tiền tố MT01_ (dữ liệu Mock Test 01)."));
                        rowValid = false;
                    } else if (!seenFileStimCodes.add(low)) {
                        errors.add(errItem("Stimuli", excelRowNum, "stimulus_code", "Trùng stimulus_code '" + code + "' trong sheet Stimuli."));
                        rowValid = false;
                    } else if (existingStimuliSkills.containsKey(low)) {
                        errors.add(errItem("Stimuli", excelRowNum, "stimulus_code", "Stimulus '" + code + "' đã tồn tại trong CSDL (không hỗ trợ ghi đè)."));
                        rowValid = false;
                    }
                }

                String skill = skillRaw != null ? skillRaw.toUpperCase(Locale.ROOT) : "";
                if (!VALID_SKILLS.contains(skill)) {
                    errors.add(errItem("Stimuli", excelRowNum, "skill", "Skill không hợp lệ (LISTENING, READING, SPEAKING, WRITING)."));
                    rowValid = false;
                }

                Integer partId = null;
                if (partCode != null) {
                    Part p = partByCode.get(partCode.toLowerCase(Locale.ROOT));
                    if (p == null) {
                        errors.add(errItem("Stimuli", excelRowNum, "part_code", "Part '" + partCode + "' không tồn tại."));
                        rowValid = false;
                    } else if (!p.getSkill().equalsIgnoreCase(skill)) {
                        errors.add(errItem("Stimuli", excelRowNum, "part_code", "Part " + p.getCode() + " không thuộc kỹ năng " + skill + "."));
                        rowValid = false;
                    } else {
                        partId = p.getId();
                    }
                }

                String stimType = typeRaw != null ? typeRaw : ("LISTENING".equals(skill) ? "AUDIO_GROUP" : "PASSAGE");
                if (stimType.length() > 40) {
                    errors.add(errItem("Stimuli", excelRowNum, "stimulus_type", "stimulus_type tối đa 40 ký tự."));
                    rowValid = false;
                }

                if (audioUrl != null && !validMediaPaths.contains(audioUrl)) {
                    errors.add(errItem("Stimuli", excelRowNum, "audio_url", "Đường dẫn audio '" + audioUrl + "' chưa có trong Thư viện Media."));
                    rowValid = false;
                }
                if (imageUrl != null && !validMediaPaths.contains(imageUrl)) {
                    errors.add(errItem("Stimuli", excelRowNum, "image_url", "Đường dẫn ảnh '" + imageUrl + "' chưa có trong Thư viện Media."));
                    rowValid = false;
                }
                if (documentsJson != null && JsonUtil.parseListOfObjectsOrEmpty(documentsJson).isEmpty() && !"[]".equals(documentsJson)) {
                    errors.add(errItem("Stimuli", excelRowNum, "documents_json", "documents_json phải là JSON array hợp lệ."));
                    rowValid = false;
                }

                if (rowValid) {
                    Stimulus st = new Stimulus();
                    st.setStimulusCode(code);
                    st.setPartId(partId);
                    st.setSkill(skill);
                    st.setStimulusType(stimType);
                    st.setTitle(title);
                    st.setContentText(contentText);
                    st.setTranslationVi(translationVi);
                    st.setAudioUrl(audioUrl);
                    st.setImageUrl(imageUrl);
                    st.setTranscriptEn(transcriptEn);
                    st.setTranscriptVi(transcriptVi);
                    st.setDocumentsJson(documentsJson);
                    stimuliToInsert.add(st);
                    fileStimuliByCode.put(code.toLowerCase(Locale.ROOT), st);

                    Map<String, Object> sp = new LinkedHashMap<>();
                    sp.put("rowNumber", excelRowNum);
                    sp.put("stimulusCode", code);
                    sp.put("skill", skill);
                    sp.put("stimulusType", stimType);
                    sp.put("title", title);
                    stimulusPreviews.add(sp);
                }
            }

            // Parse & validate Questions sheet
            List<QuestionToInsert> validQuestions = new ArrayList<>();
            List<Map<String, Object>> previewRows = new ArrayList<>();
            Set<String> seenFileQuestionCodes = new HashSet<>();

            int totalRows = 0;
            int validCount = 0;
            int invalidCount = 0;
            int duplicateCount = 0;
            int skippedCount = 0;

            for (int r = 1; r <= qSheet.getLastRowNum(); r++) {
                Row row = qSheet.getRow(r);
                if (isRowBlank(row, qHeader, fmt)) continue;
                totalRows++;
                int excelRowNum = r + 1;

                String qCode = getCellText(row, qHeader, "question_code", fmt);
                String skillRaw = getCellText(row, qHeader, "skill", fmt);
                String partCode = getCellText(row, qHeader, "part_code", fmt);
                String qTypeRaw = getCellText(row, qHeader, "question_type", fmt);
                String topicName = getCellText(row, qHeader, "topic_name", fmt);
                String levelName = getCellText(row, qHeader, "level_name", fmt);
                String stimCode = getCellText(row, qHeader, "stimulus_code", fmt);
                String stimOrderRaw = getCellText(row, qHeader, "stimulus_order", fmt);
                String content = getCellText(row, qHeader, "content", fmt);
                String optA = getCellText(row, qHeader, "option_a", fmt);
                String optB = getCellText(row, qHeader, "option_b", fmt);
                String optC = getCellText(row, qHeader, "option_c", fmt);
                String optD = getCellText(row, qHeader, "option_d", fmt);
                String correctAnsRaw = getCellText(row, qHeader, "correct_answer", fmt);
                String explanation = getCellText(row, qHeader, "explanation", fmt);
                String explanationDetail = getCellText(row, qHeader, "explanation_detail", fmt);
                String translationVi = getCellText(row, qHeader, "translation_vi", fmt);
                String passageText = getCellText(row, qHeader, "passage_text", fmt);
                String audioUrl = getCellText(row, qHeader, "audio_url", fmt);
                String imageUrl = getCellText(row, qHeader, "image_url", fmt);
                String transcriptEn = getCellText(row, qHeader, "transcript_en", fmt);
                String transcriptVi = getCellText(row, qHeader, "transcript_vi", fmt);
                String taskNumberRaw = getCellText(row, qHeader, "task_number", fmt);
                String prepSecRaw = getCellText(row, qHeader, "prep_seconds", fmt);
                String respSecRaw = getCellText(row, qHeader, "response_seconds", fmt);
                String playLimitRaw = getCellText(row, qHeader, "play_limit", fmt);
                String timeNote = getCellText(row, qHeader, "time_note", fmt);
                String keywords = getCellText(row, qHeader, "keywords", fmt);
                String sampleAnswer = getCellText(row, qHeader, "sample_answer", fmt);
                String rubric = getCellText(row, qHeader, "rubric", fmt);
                String hideOptRaw = getCellText(row, qHeader, "hide_options_during_test", fmt);
                String hideContentRaw = getCellText(row, qHeader, "hide_content_during_test", fmt);

                List<Map<String, Object>> rowErrors = new ArrayList<>();
                boolean isDbDuplicate = false;

                if (qCode == null) {
                    rowErrors.add(errItem("Questions", excelRowNum, "question_code", "Mã question_code là bắt buộc."));
                } else {
                    String lowCode = qCode.toLowerCase(Locale.ROOT);
                    if (qCode.length() > 100) {
                        rowErrors.add(errItem("Questions", excelRowNum, "question_code", "Mã question_code tối đa 100 ký tự."));
                    } else if (lowCode.startsWith("mt01_")) {
                        rowErrors.add(errItem("Questions", excelRowNum, "question_code", "Không được dùng tiền tố MT01_ của Mock Test 01."));
                    } else if (!seenFileQuestionCodes.add(lowCode)) {
                        duplicateCount++;
                        rowErrors.add(errItem("Questions", excelRowNum, "question_code", "Trùng question_code '" + qCode + "' ngay trong file Excel."));
                    } else if (existingQuestionCodes.contains(lowCode)) {
                        duplicateCount++;
                        isDbDuplicate = true;
                        if ("REJECT".equals(duplicatePolicy)) {
                            rowErrors.add(errItem("Questions", excelRowNum, "question_code", "Mã question_code '" + qCode + "' đã tồn tại trong CSDL."));
                        }
                    }
                }

                // Nếu bỏ qua do trùng DB ở chế độ SKIP -> không kiểm lỗi ghi DB mà đưa vào danh sách SKIPPED rõ ràng
                if (isDbDuplicate && "SKIP".equals(duplicatePolicy) && rowErrors.isEmpty()) {
                    skippedCount++;
                    previewRows.add(previewRow(excelRowNum, qCode, skillRaw, partCode, qTypeRaw, content, "SKIPPED",
                            "Bỏ qua do trùng question_code trong CSDL."));
                    continue;
                }

                String skill = skillRaw != null ? skillRaw.toUpperCase(Locale.ROOT) : "";
                if (!VALID_SKILLS.contains(skill)) {
                    rowErrors.add(errItem("Questions", excelRowNum, "skill", "Skill không hợp lệ (LISTENING, READING, SPEAKING, WRITING)."));
                }

                Part matchedPart = partCode != null ? partByCode.get(partCode.toLowerCase(Locale.ROOT)) : null;
                if (matchedPart == null) {
                    rowErrors.add(errItem("Questions", excelRowNum, "part_code", "Part '" + (partCode != null ? partCode : "") + "' không tồn tại trong bảng parts."));
                } else if (VALID_SKILLS.contains(skill) && !matchedPart.getSkill().equalsIgnoreCase(skill)) {
                    rowErrors.add(errItem("Questions", excelRowNum, "part_code", "Part '" + matchedPart.getCode() + "' thuộc " + matchedPart.getSkill() + ", không khớp với skill " + skill + "."));
                }

                String qType = qTypeRaw != null ? qTypeRaw.toUpperCase(Locale.ROOT) : "";
                if (!VALID_QUESTION_TYPES.contains(qType)) {
                    rowErrors.add(errItem("Questions", excelRowNum, "question_type", "question_type phải là MCQ, SPEAKING hoặc WRITING."));
                } else if (VALID_SKILLS.contains(skill)) {
                    String expectedType = "SPEAKING".equals(skill) ? "SPEAKING" : ("WRITING".equals(skill) ? "WRITING" : "MCQ");
                    if (!qType.equals(expectedType)) {
                        rowErrors.add(errItem("Questions", excelRowNum, "question_type", "Kỹ năng " + skill + " yêu cầu question_type=" + expectedType + "."));
                    }
                }

                if (content == null) {
                    rowErrors.add(errItem("Questions", excelRowNum, "content", "Nội dung câu hỏi không được trống."));
                }

                // Kiểm tra đáp án & phương án theo loại Part/Skill
                boolean isPart2 = matchedPart != null && matchedPart.getCode().toLowerCase(Locale.ROOT).matches("part\\s*2\\b.*");
                String normalizedCorrectAns = null;
                if ("MCQ".equals(qType)) {
                    String ans = correctAnsRaw != null ? correctAnsRaw.toUpperCase(Locale.ROOT) : "";
                    if (isPart2) {
                        if (optA == null || optB == null || optC == null) {
                            rowErrors.add(errItem("Questions", excelRowNum, "option_a..c", "Part 2 yêu cầu đủ 3 phương án A, B, C."));
                        }
                        if (optD != null) {
                            rowErrors.add(errItem("Questions", excelRowNum, "option_d", "Part 2 chỉ có 3 lựa chọn A/B/C, option_d bắt buộc phải để trống."));
                        }
                        if (!VALID_PART2_ANSWERS.contains(ans)) {
                            rowErrors.add(errItem("Questions", excelRowNum, "correct_answer", "Đáp án Part 2 phải là A, B hoặc C."));
                        } else {
                            normalizedCorrectAns = ans;
                        }
                    } else {
                        if (optA == null || optB == null || optC == null || optD == null) {
                            rowErrors.add(errItem("Questions", excelRowNum, "option_a..d", "Câu hỏi MCQ cần đủ 4 phương án A, B, C, D."));
                        }
                        if (!VALID_ANSWERS.contains(ans)) {
                            rowErrors.add(errItem("Questions", excelRowNum, "correct_answer", "Đáp án đúng phải là A, B, C hoặc D."));
                        } else {
                            normalizedCorrectAns = ans;
                        }
                    }
                } else if ("SPEAKING".equals(qType) || "WRITING".equals(qType)) {
                    if (correctAnsRaw != null) {
                        rowErrors.add(errItem("Questions", excelRowNum, "correct_answer", qType + " là nhiệm vụ phi trắc nghiệm, không điền correct_answer."));
                    }
                    if (optA != null || optB != null || optC != null || optD != null) {
                        rowErrors.add(errItem("Questions", excelRowNum, "option_a..d", qType + " không sử dụng phương án trắc nghiệm A/B/C/D."));
                    }
                }

                // Topic / Level lookup
                Integer topicId = null;
                if (topicName != null) {
                    Topic t = topicByName.get(topicName.toLowerCase(Locale.ROOT));
                    if (t == null) {
                        rowErrors.add(errItem("Questions", excelRowNum, "topic_name", "Chủ đề '" + topicName + "' chưa tồn tại."));
                    } else {
                        topicId = t.getId();
                    }
                }
                Integer levelId = null;
                if (levelName != null) {
                    Level lv = levelByName.get(levelName.toLowerCase(Locale.ROOT));
                    if (lv == null) {
                        rowErrors.add(errItem("Questions", excelRowNum, "level_name", "Mức độ '" + levelName + "' chưa tồn tại."));
                    } else {
                        levelId = lv.getId();
                    }
                }

                // Stimulus lookup (trong file hoặc trong DB)
                String resolvedStimCode = null;
                if (stimCode != null) {
                    String lowStim = stimCode.toLowerCase(Locale.ROOT);
                    String stimSkill = null;
                    if (fileStimuliByCode.containsKey(lowStim)) {
                        stimSkill = fileStimuliByCode.get(lowStim).getSkill();
                        resolvedStimCode = fileStimuliByCode.get(lowStim).getStimulusCode();
                    } else if (existingStimuliSkills.containsKey(lowStim)) {
                        stimSkill = existingStimuliSkills.get(lowStim);
                        resolvedStimCode = stimCode;
                    } else {
                        rowErrors.add(errItem("Questions", excelRowNum, "stimulus_code",
                                "Stimulus '" + stimCode + "' không có trong sheet Stimuli hoặc CSDL."));
                    }
                    if (stimSkill != null && VALID_SKILLS.contains(skill) && !stimSkill.equalsIgnoreCase(skill)) {
                        rowErrors.add(errItem("Questions", excelRowNum, "stimulus_code",
                                "Stimulus '" + stimCode + "' thuộc " + stimSkill + ", không khớp kỹ năng " + skill + "."));
                    }
                }

                // Media check (chỉ cho phép tài nguyên đã đăng ký trong media_assets)
                if (audioUrl != null && !validMediaPaths.contains(audioUrl)) {
                    rowErrors.add(errItem("Questions", excelRowNum, "audio_url",
                            "Đường dẫn audio '" + audioUrl + "' chưa có trong Thư viện Media."));
                }
                if (imageUrl != null && !validMediaPaths.contains(imageUrl)) {
                    rowErrors.add(errItem("Questions", excelRowNum, "image_url",
                            "Đường dẫn ảnh '" + imageUrl + "' chưa có trong Thư viện Media."));
                }

                // Numeric fields
                Integer stimulusOrder = parseOptionalInt(stimOrderRaw, 1, "Questions", excelRowNum, "stimulus_order", rowErrors);
                Integer taskNumber = parseOptionalInt(taskNumberRaw, 1, "Questions", excelRowNum, "task_number", rowErrors);
                Integer prepSeconds = parseOptionalInt(prepSecRaw, 0, "Questions", excelRowNum, "prep_seconds", rowErrors);
                Integer responseSeconds = parseOptionalInt(respSecRaw, 1, "Questions", excelRowNum, "response_seconds", rowErrors);
                Integer playLimit = parseOptionalInt(playLimitRaw, 1, "Questions", excelRowNum, "play_limit", rowErrors);

                if (!rowErrors.isEmpty()) {
                    invalidCount++;
                    errors.addAll(rowErrors);
                    previewRows.add(previewRow(excelRowNum, qCode, skill, partCode, qType, content, "INVALID",
                            String.valueOf(rowErrors.get(0).get("message"))));
                    continue;
                }

                Question q = new Question();
                q.setQuestionCode(qCode);
                q.setPartId(matchedPart.getId());
                q.setPart(matchedPart.getCode());
                q.setQuestionType(qType);
                q.setTopicId(topicId);
                q.setLevelId(levelId);
                q.setStimulusOrder(stimulusOrder);
                q.setContent(content);
                q.setOptionA(optA);
                q.setOptionB(optB);
                q.setOptionC(optC);
                q.setOptionD(isPart2 || !"MCQ".equals(qType) ? null : optD);
                q.setCorrectAnswer(normalizedCorrectAns);
                q.setExplanation(explanation != null ? explanation : "");
                q.setExplanationDetail(explanationDetail);
                q.setTranslationVi(translationVi);
                q.setPassageText(passageText);
                q.setAudioUrl(audioUrl);
                q.setImageUrl(imageUrl);
                q.setTranscriptEn(transcriptEn);
                q.setTranscriptVi(transcriptVi);
                q.setTaskNumber(taskNumber);
                q.setPrepSeconds(prepSeconds);
                q.setResponseSeconds(responseSeconds);
                q.setPlayLimit(playLimit);
                q.setTimeNote(timeNote);
                q.setKeywords(keywords);
                q.setSampleAnswer(sampleAnswer);
                q.setRubric(rubric);
                q.setHideOptionsDuringTest(parseBool(hideOptRaw));
                q.setHideContentDuringTest(parseBool(hideContentRaw));

                validQuestions.add(new QuestionToInsert(q, resolvedStimCode, excelRowNum));
                validCount++;
                previewRows.add(previewRow(excelRowNum, qCode, skill, matchedPart.getCode(), qType, content, "VALID", "Sẵn sàng nhập"));
            }

            if (totalRows == 0 && stimuliToInsert.isEmpty()) {
                errors.add(errItem("Questions", 0, "Data", "File Excel chưa có dòng dữ liệu câu hỏi nào để import."));
            }

            boolean canConfirm = errors.isEmpty() && invalidCount == 0 && validCount > 0;
            String batchToken = null;
            if (canConfirm) {
                batchToken = "imp_" + UUID.randomUUID().toString().replace("-", "");
                stagedBatches.put(batchToken, new StagedImportBatch(
                        batchToken,
                        adminUserId,
                        tempFile,
                        Instant.now().plusSeconds(STAGING_TTL_SECONDS),
                        stimuliToInsert,
                        validQuestions,
                        totalRows,
                        duplicateCount,
                        skippedCount
                ));
                keepTempFile = true;
            }

            return buildValidationResponse(batchToken, duplicatePolicy, totalRows, validCount, invalidCount,
                    duplicateCount, skippedCount, previewRows, stimulusPreviews, errors);

        } catch (ImportException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ImportException(HttpStatus.BAD_REQUEST,
                    "Tệp Excel bị hỏng hoặc không đúng định dạng .xlsx OOXML hợp lệ.");
        } finally {
            if (!keepTempFile) {
                deleteQuietly(tempFile);
            }
        }
    }

    @Transactional
    public Map<String, Object> confirmImport(String batchToken, Integer adminUserId) {
        cleanupExpiredBatches();

        if (batchToken == null || batchToken.isBlank()) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "Thiếu batchToken xác nhận import.");
        }

        StagedImportBatch batch = stagedBatches.get(batchToken.trim());
        if (batch == null) {
            throw new ImportException(HttpStatus.NOT_FOUND,
                    "Phiên xem trước import không tồn tại hoặc đã hết hạn. Vui lòng kiểm tra lại tệp Excel.");
        }
        if (batch.uploadedByUserId() != null && !batch.uploadedByUserId().equals(adminUserId)) {
            throw new ImportException(HttpStatus.FORBIDDEN,
                    "Bạn không có quyền xác nhận phiên import của Quản trị viên khác.");
        }

        stagedBatches.remove(batchToken.trim());
        try {
            if (Instant.now().isAfter(batch.expiresAt())) {
                throw new ImportException(HttpStatus.GONE, "Phiên xem trước import đã hết hạn. Vui lòng tải lên lại.");
            }

            Map<String, Integer> stimIdByCode = new HashMap<>();
            // 1. Insert new Stimuli & record their IDs
            for (Stimulus st : batch.stimuliToInsert()) {
                if (stimulusDAO.findByCode(st.getStimulusCode()).isPresent()) {
                    throw new ImportException(HttpStatus.CONFLICT,
                            "Stimulus '" + st.getStimulusCode() + "' vừa được tạo trùng trong CSDL. Toàn bộ batch đã rollback.");
                }
                Stimulus savedStim = stimulusDAO.save(st);
                stimIdByCode.put(st.getStimulusCode().toLowerCase(Locale.ROOT), savedStim.getId());
            }

            // 2. Insert all valid Questions inside transaction
            int insertedQuestions = 0;
            for (QuestionToInsert item : batch.questionsToInsert()) {
                Question q = item.question();
                if (questionDAO.findByQuestionCode(q.getQuestionCode()).isPresent()) {
                    throw new ImportException(HttpStatus.CONFLICT,
                            "Mã câu hỏi '" + q.getQuestionCode() + "' tại dòng " + item.excelRowNumber()
                                    + " đã tồn tại trong CSDL. Toàn bộ batch đã rollback.");
                }
                if (item.stimulusCode() != null) {
                    String lowStim = item.stimulusCode().toLowerCase(Locale.ROOT);
                    Integer stimId = stimIdByCode.get(lowStim);
                    if (stimId == null) {
                        stimId = stimulusDAO.findByCode(item.stimulusCode())
                                .map(Stimulus::getId)
                                .orElseThrow(() -> new ImportException(HttpStatus.BAD_REQUEST,
                                        "Không tìm thấy Stimulus '" + item.stimulusCode() + "' khi xác nhận import."));
                    }
                    q.setStimulusId(stimId);
                }
                questionDAO.addQuestionFull(q, null);
                insertedQuestions++;
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", "Import thành công " + insertedQuestions + " câu hỏi và "
                    + batch.stimuliToInsert().size() + " Stimulus.");
            body.put("importedQuestions", insertedQuestions);
            body.put("importedStimuli", batch.stimuliToInsert().size());
            body.put("skippedCount", batch.skippedCount());
            body.put("duplicateCount", batch.duplicateDbCount());
            return body;
        } catch (DataIntegrityViolationException ex) {
            throw new ImportException(HttpStatus.CONFLICT,
                    "Xung đột dữ liệu trong CSDL khi import. Toàn bộ giao dịch đã rollback an toàn.");
        } finally {
            deleteQuietly(batch.tempFilePath());
        }
    }

    public void cleanupExpiredBatches() {
        Instant now = Instant.now();
        for (Map.Entry<String, StagedImportBatch> entry : stagedBatches.entrySet()) {
            if (now.isAfter(entry.getValue().expiresAt())) {
                StagedImportBatch removed = stagedBatches.remove(entry.getKey());
                if (removed != null) {
                    deleteQuietly(removed.tempFilePath());
                }
            }
        }
    }

    private void validateUploadedExcelMetadata(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "Vui lòng chọn tệp Excel (.xlsx) không rỗng.");
        }
        if (file.getSize() > MAX_IMPORT_BYTES) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "Dung lượng tệp Excel tối đa 5MB.");
        }
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename().trim().toLowerCase(Locale.ROOT) : "";
        if (!name.endsWith(".xlsx")) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "Chỉ hỗ trợ định dạng Microsoft Excel (.xlsx).");
        }
        String mime = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
        String cleanMime = mime.contains(";") ? mime.substring(0, mime.indexOf(';')).trim() : mime;
        if (!cleanMime.isEmpty() && !ALLOWED_UPLOAD_MIMES.contains(cleanMime)) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "MIME type tệp tải lên không phải Excel (.xlsx) hợp lệ.");
        }
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B || bytes[2] != 0x03 || bytes[3] != 0x04) {
                throw new ImportException(HttpStatus.BAD_REQUEST, "Chữ ký nhị phân (magic bytes) của tệp không phải .xlsx hợp lệ.");
            }
        } catch (IOException ex) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "Không đọc được nội dung tệp tải lên.");
        }
    }

    private Path writeTempUploadFile(MultipartFile file) {
        Path tmpDir = Paths.get(uploadDir, "tmp-import").toAbsolutePath().normalize();
        String safeName = "imp_" + UUID.randomUUID().toString().replace("-", "") + ".xlsx";
        Path target = tmpDir.resolve(safeName).normalize();
        if (!target.startsWith(tmpDir)) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "Đường dẫn tệp tạm không hợp lệ.");
        }
        try {
            Files.createDirectories(tmpDir);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException ex) {
            deleteQuietly(target);
            throw new ImportException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo vùng đệm tệp tạm để kiểm tra.");
        }
    }

    private Map<String, Integer> readHeaderIndexMap(Sheet sheet) {
        Map<String, Integer> map = new LinkedHashMap<>();
        Row headerRow = sheet.getRow(0);
        if (headerRow == null) return map;
        DataFormatter fmt = new DataFormatter(Locale.ROOT);
        for (int i = 0; i < headerRow.getLastCellNum(); i++) {
            String key = fmt.formatCellValue(headerRow.getCell(i));
            if (key != null && !key.trim().isEmpty()) {
                map.put(key.trim().toLowerCase(Locale.ROOT), i);
            }
        }
        return map;
    }

    private void checkRequiredHeaders(
            String sheetName,
            Map<String, Integer> headerMap,
            List<String> requiredCols,
            List<Map<String, Object>> errors) {
        for (String col : requiredCols) {
            if (!headerMap.containsKey(col.toLowerCase(Locale.ROOT))) {
                errors.add(errItem(sheetName, 1, col, "Thiếu cột bắt buộc '" + col + "' ở hàng tiêu đề (dòng 1)."));
            }
        }
    }

    private boolean isRowBlank(Row row, Map<String, Integer> headerMap, DataFormatter fmt) {
        if (row == null) return true;
        for (Integer idx : headerMap.values()) {
            Cell c = row.getCell(idx);
            String val = c != null ? fmt.formatCellValue(c) : "";
            if (val != null && !val.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private String getCellText(Row row, Map<String, Integer> headerMap, String col, DataFormatter fmt) {
        Integer idx = headerMap.get(col.toLowerCase(Locale.ROOT));
        if (idx == null) return null;
        Cell cell = row.getCell(idx);
        if (cell == null) return null;
        String val = fmt.formatCellValue(cell);
        if (val == null || val.trim().isEmpty()) return null;
        return val.trim();
    }

    private Integer parseOptionalInt(
            String raw,
            int minVal,
            String sheet,
            int rowNum,
            String col,
            List<Map<String, Object>> rowErrors) {
        if (raw == null) return null;
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < minVal) {
                rowErrors.add(errItem(sheet, rowNum, col, col + " phải >= " + minVal + "."));
                return null;
            }
            return val;
        } catch (NumberFormatException ex) {
            rowErrors.add(errItem(sheet, rowNum, col, col + " phải là số nguyên hợp lệ."));
            return null;
        }
    }

    private boolean parseBool(String raw) {
        if (raw == null) return false;
        String v = raw.trim().toLowerCase(Locale.ROOT);
        return "true".equals(v) || "1".equals(v) || "yes".equals(v);
    }

    private String normalizeDuplicatePolicy(String raw) {
        if (raw == null || raw.isBlank()) return "REJECT";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if (!"REJECT".equals(up) && !"SKIP".equals(up)) {
            throw new ImportException(HttpStatus.BAD_REQUEST, "duplicatePolicy chỉ hỗ trợ REJECT hoặc SKIP.");
        }
        return up;
    }

    private Map<String, Object> errItem(String sheet, int rowNumber, String column, String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sheet", sheet);
        m.put("rowNumber", rowNumber);
        m.put("column", column);
        m.put("message", message);
        return m;
    }

    private Map<String, Object> previewRow(
            int rowNumber, String qCode, String skill, String part, String qType, String content, String status, String note) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rowNumber", rowNumber);
        m.put("questionCode", qCode);
        m.put("skill", skill);
        m.put("partCode", part);
        m.put("questionType", qType);
        m.put("content", content);
        m.put("status", status);
        m.put("note", note);
        return m;
    }

    private Map<String, Object> buildValidationResponse(
            String batchToken,
            String duplicatePolicy,
            int totalRows,
            int validCount,
            int invalidCount,
            int duplicateCount,
            int skippedCount,
            List<Map<String, Object>> previewRows,
            List<Map<String, Object>> stimulusPreviews,
            List<Map<String, Object>> errors) {
        boolean canConfirm = batchToken != null && invalidCount == 0 && errors.isEmpty() && validCount > 0;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("validationPassed", canConfirm);
        body.put("canConfirm", canConfirm);
        body.put("batchToken", batchToken);
        body.put("duplicatePolicy", duplicatePolicy);
        body.put("totalRows", totalRows);
        body.put("validCount", validCount);
        body.put("invalidCount", invalidCount);
        body.put("duplicateCount", duplicateCount);
        body.put("skippedCount", skippedCount);
        body.put("newStimuliCount", stimulusPreviews.size());
        body.put("previewRows", previewRows.size() > 100 ? previewRows.subList(0, 100) : previewRows);
        body.put("stimulusPreviews", stimulusPreviews);
        body.put("errors", errors);
        return body;
    }

    private void deleteQuietly(Path p) {
        try {
            if (p != null) Files.deleteIfExists(p);
        } catch (IOException ignored) {
        }
    }
}
