package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class Wp63QuestionBankManagementTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private MockHttpSession loginAs(String email, String password) throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, email, password);
    }

    private byte[] validJpegBytes() {
        return new byte[]{
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 'J', 'F', 'I', 'F', 0x00, 0x01
        };
    }

    private byte[] validPngBytes() {
        return new byte[]{
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 'I', 'H', 'D', 'R'
        };
    }

    private byte[] validMp3Bytes() {
        return new byte[]{
                'I', 'D', '3', 0x03, 0x00, 0x00, 0x00, 0x00, 0x00, 0x10,
                (byte) 0xFF, (byte) 0xFB, (byte) 0x90, 0x64
        };
    }

    private void deleteUploadedFileIfManaged(String filePath, String mediaType) {
        if (filePath == null || !filePath.startsWith("/api/media/files/")) {
            return;
        }
        String fileName = filePath.substring("/api/media/files/".length());
        String subFolder = "IMAGE".equalsIgnoreCase(mediaType) ? "images" : "audio";
        Path p = Paths.get(uploadDir, "toeic-media", subFolder).toAbsolutePath().normalize().resolve(fileName);
        try {
            Files.deleteIfExists(p);
        } catch (Exception ignored) {
        }
    }

    @Test
    @DisplayName("WP-6.3 Auth & CSRF: Guest/STUDENT bị chặn 403 trên mọi API quản trị; thiếu/sai CSRF trả 403")
    void testAuthAndCsrfEnforcement() throws Exception {
        String topicJson = "{\"name\":\"CSRF Guard Topic\",\"description\":\"Desc\"}";
        String stimJson = "{\"stimulusCode\":\"STIM_AUTH_TEST\",\"skill\":\"READING\",\"title\":\"T\"}";
        MockMultipartFile jpg = new MockMultipartFile("file", "photo.jpg", "image/jpeg", validJpegBytes());

        // 1. Guest -> 403 trên mọi endpoint Admin & Questions write
        mockMvc.perform(get("/api/admin/questions/paged")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/stimuli")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/media")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/parts")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/topics")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/levels")).andExpect(status().isForbidden());

        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/admin/topics"))
                        .contentType(MediaType.APPLICATION_JSON).content(topicJson))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/admin/stimuli"))
                        .contentType(MediaType.APPLICATION_JSON).content(stimJson))
                .andExpect(status().isForbidden());
        CsrfTestSupport.CsrfSession anonSession = CsrfTestSupport.startAnonymousSession(mockMvc);
        mockMvc.perform(multipart("/api/admin/media/upload")
                        .file(jpg)
                        .param("mediaType", "IMAGE")
                        .session(anonSession.session())
                        .header(CsrfTestSupport.CSRF_HEADER, anonSession.token()))
                .andExpect(status().isForbidden());

        // 2. STUDENT đã đăng nhập + CSRF hợp lệ -> vẫn bị AdminInterceptor chặn 403
        MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
        mockMvc.perform(get("/api/admin/questions/paged").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/stimuli").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/media").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/parts").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/admin/topics"))
                        .contentType(MediaType.APPLICATION_JSON).content(topicJson))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, delete("/api/questions/1/exams/1")))
                .andExpect(status().isForbidden());

        // 3. ADMIN thiếu CSRF hoặc sai CSRF -> 403
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        mockMvc.perform(post("/api/admin/topics")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content(topicJson))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/stimuli")
                        .session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "invalid-csrf-token")
                        .contentType(MediaType.APPLICATION_JSON).content(stimJson))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/admin/media/upload")
                        .file(jpg)
                        .param("mediaType", "IMAGE")
                        .session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "wrong-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("WP-6.3 Question CRUD: Hỗ trợ 4 kỹ năng, Part 2 (3 đáp án), S&W phi-MCQ, lọc/phân trang DB, bảo toàn edit và chặn xóa 409")
    void testQuestionBankLifecycleAndProtection() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        String tag = String.valueOf(System.nanoTime());

        Integer mcqId = null;
        Integer p2Id = null;
        Integer spkId = null;
        Integer wrtId = null;
        Integer stimListenId = null;
        Integer unusedExamId = null;
        Integer linkedExamQId = null;

        try {
            // A. Tạo Stimulus Listening để kiểm tra tương thích kỹ năng
            MvcResult stimRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/stimuli"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "stimulusCode":"STIM_L_%s",
                                      "skill":"LISTENING",
                                      "partId":3,
                                      "stimulusType":"AUDIO_GROUP",
                                      "title":"Office Printer Conversation %s",
                                      "transcriptEn":"M: Did you order the toner? W: Yes, yesterday."
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isCreated())
                    .andReturn();
            stimListenId = JsonPath.read(stimRes.getResponse().getContentAsString(), "$.item.id");

            // B. Tạo câu Part 5 MCQ (độc lập, chưa gắn đề)
            MvcResult createMcq = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP63-P5-%s",
                                      "part":"Part 5",
                                      "topicId":1,
                                      "levelId":2,
                                      "content":"The revised budget proposal %s requires executive sign-off.",
                                      "optionA":"still",
                                      "optionB":"yet",
                                      "optionC":"already",
                                      "optionD":"soon",
                                      "correctAnswer":"A",
                                      "translationVi":"Ban de xuat ngan sach sua doi van can phe duyet.",
                                      "explanation":"Trang tu still bo nghia dong tu requires.",
                                      "explanationDetail":"Chi tiet: A dung vi dien ta hanh dong van tiep tuc."
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.question.questionCode").value("WP63-P5-" + tag))
                    .andExpect(jsonPath("$.question.questionType").value("MCQ"))
                    .andExpect(jsonPath("$.question.examId").value(nullValue()))
                    .andReturn();
            mcqId = JsonPath.read(createMcq.getResponse().getContentAsString(), "$.id");

            // Trùng questionCode -> 409 Conflict
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP63-P5-%s",
                                      "part":"Part 5",
                                      "content":"Duplicate code test",
                                      "optionA":"A","optionB":"B","optionC":"C","optionD":"D",
                                      "correctAnswer":"B"
                                    }
                                    """.formatted(tag)))
                    .andExpect(status().isConflict());

            // C. Tạo câu Part 2 (chỉ 3 đáp án A, B, C; optionD = null)
            MvcResult createP2 = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP63-P2-%s",
                                      "part":"Part 2",
                                      "topicId":1,
                                      "levelId":1,
                                      "content":"When is the quarterly review %s scheduled?",
                                      "optionA":"At 2 P.M. in room 4B.",
                                      "optionB":"Yes, I reviewed the file.",
                                      "optionC":"Mr. Patel led the meeting.",
                                      "optionD":"Should be ignored",
                                      "correctAnswer":"A",
                                      "hideOptionsDuringTest":true,
                                      "hideContentDuringTest":true,
                                      "playLimit":1,
                                      "explanation":"When -> thoi gian A"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.question.optionD").value(nullValue()))
                    .andExpect(jsonPath("$.question.hideOptionsDuringTest").value(true))
                    .andExpect(jsonPath("$.question.playLimit").value(1))
                    .andReturn();
            p2Id = JsonPath.read(createP2.getResponse().getContentAsString(), "$.id");

            // D. Tạo Speaking & Writing phi-MCQ (correctAnswer == null)
            MvcResult createSpk = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP63-SPK-%s",
                                      "part":"Speaking",
                                      "questionType":"SPEAKING",
                                      "topicId":2,
                                      "levelId":2,
                                      "taskNumber":11,
                                      "prepSeconds":30,
                                      "responseSeconds":60,
                                      "timeNote":"30s prep / 60s response",
                                      "keywords":"hybrid work, productivity, communication",
                                      "content":"Do you prefer working remotely %s or in an office?",
                                      "sampleAnswer":"Working in a hybrid model offers the best balance...",
                                      "rubric":"Pronunciation, intonation, coherence, vocabulary",
                                      "explanation":"Speaking Task 11 Express an Opinion"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.question.questionType").value("SPEAKING"))
                    .andExpect(jsonPath("$.question.correctAnswer").value(nullValue()))
                    .andExpect(jsonPath("$.question.prepSeconds").value(30))
                    .andExpect(jsonPath("$.question.responseSeconds").value(60))
                    .andExpect(jsonPath("$.question.rubric").value(containsString("Pronunciation")))
                    .andReturn();
            spkId = JsonPath.read(createSpk.getResponse().getContentAsString(), "$.id");

            MvcResult createWrt = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP63-WRT-%s",
                                      "part":"Writing",
                                      "questionType":"WRITING",
                                      "taskNumber":8,
                                      "responseSeconds":1800,
                                      "content":"Write an opinion essay %s about flexible schedules.",
                                      "sampleAnswer":"Flexible schedules allow employees to...",
                                      "rubric":"Grammar, essay organization, supporting reasons"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.question.questionType").value("WRITING"))
                    .andExpect(jsonPath("$.question.correctAnswer").value(nullValue()))
                    .andReturn();
            wrtId = JsonPath.read(createWrt.getResponse().getContentAsString(), "$.id");

            // E. Reject invalid payloads -> 400
            // 1. Part 5 gán questionType SPEAKING -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"part\":\"Part 5\",\"questionType\":\"SPEAKING\",\"content\":\"Mismatch\"}"))
                    .andExpect(status().isBadRequest());
            // 2. Speaking gán questionType MCQ -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"part\":\"Speaking\",\"questionType\":\"MCQ\",\"content\":\"Mismatch\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\"}"))
                    .andExpect(status().isBadRequest());
            // 3. Part 5 (READING) gắn Stimulus LISTENING -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "part":"Part 5",
                                      "stimulusId":%d,
                                      "content":"Wrong skill stimulus link",
                                      "optionA":"A","optionB":"B","optionC":"C","optionD":"D","correctAnswer":"A"
                                    }
                                    """.formatted(stimListenId)))
                    .andExpect(status().isBadRequest());
            // 4. Unsafe URL -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"part\":\"Part 5\",\"imageUrl\":\"javascript:alert(1)\",\"content\":\"Bad URL\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\"}"))
                    .andExpect(status().isBadRequest());

            // F. Partial Update bảo toàn fields không gửi lên (rubric, prepSeconds, topicId)
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/questions/" + spkId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "content":"Updated Speaking Opinion %s",
                                      "explanation":"Updated guidance"
                                    }
                                    """.formatted(tag)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.question.questionCode").value("WP63-SPK-" + tag))
                    .andExpect(jsonPath("$.question.prepSeconds").value(30))
                    .andExpect(jsonPath("$.question.rubric").value(containsString("Pronunciation")))
                    .andExpect(jsonPath("$.question.topicId").value(2));

            // G. Paged Search & Multi-filter DB
            mockMvc.perform(get("/api/admin/questions/paged")
                            .param("page", "1")
                            .param("size", "2")
                            .param("search", tag)
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Total-Count", "4"))
                    .andExpect(jsonPath("$.totalItems").value(4))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.items", hasSize(2)));

            mockMvc.perform(get("/api/admin/questions/paged")
                            .param("skill", "SPEAKING")
                            .param("questionType", "SPEAKING")
                            .param("topicId", "2")
                            .param("search", tag)
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(1))
                    .andExpect(jsonPath("$.items[0].id").value(spkId));

            // Invalid pagination -> 400
            mockMvc.perform(get("/api/admin/questions/paged")
                            .param("size", "500")
                            .session(adminSession))
                    .andExpect(status().isBadRequest());

            // H. Detail endpoint + missing 404
            mockMvc.perform(get("/api/admin/questions/" + spkId).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.skill").value("SPEAKING"))
                    .andExpect(jsonPath("$.linkedExamCount").value(0))
                    .andExpect(jsonPath("$.hasExamResults").value(false));

            mockMvc.perform(get("/api/admin/questions/999999").session(adminSession)).andExpect(status().isNotFound());
            mockMvc.perform(delete("/api/questions/999999").session(adminSession).header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isNotFound());

            // I. Delete Protection: Question 1 gắn đề 1 có exam_results -> 409, unlink khỏi đề 1 cũng 409
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/1")))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/1/exams/1")))
                    .andExpect(status().isConflict());

            // J. Gắn câu mới vào đề mới chưa thi -> PUT bảo toàn link, DELETE bị chặn 409 -> unlink -> xóa thành công
            String unusedExamTitle = "WP63 Link Guard Exam " + tag;
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"" + unusedExamTitle + "\",\"durationMinutes\":30}"))
                    .andExpect(status().isCreated());
            unusedExamId = jdbcTemplate.queryForObject(
                    "SELECT id FROM exams WHERE title = ?", Integer.class, unusedExamTitle);

            MvcResult createLinkedQ = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examId":%d,
                                      "questionCode":"WP63-LNK-%s",
                                      "part":"Part 5",
                                      "content":"Linked Q %s",
                                      "optionA":"A","optionB":"B","optionC":"C","optionD":"D","correctAnswer":"C"
                                    }
                                    """.formatted(unusedExamId, tag, tag)))
                    .andExpect(status().isOk())
                    .andReturn();
            linkedExamQId = JsonPath.read(createLinkedQ.getResponse().getContentAsString(), "$.id");

            // Edit không truyền examId vẫn giữ nguyên exams_questions
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/questions/" + linkedExamQId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"explanation\":\"Preserve link\"}"))
                    .andExpect(status().isOk());
            Integer linkCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exams_questions WHERE exam_id = ? AND question_id = ?",
                    Integer.class, unusedExamId, linkedExamQId);
            assertEquals(1, linkCount);

            // Đang gắn đề -> DELETE trả 409
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/" + linkedExamQId)))
                    .andExpect(status().isConflict());

            // Gỡ khỏi đề chưa thi -> 200 -> rồi DELETE câu hỏi -> 200
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/" + linkedExamQId + "/exams/" + unusedExamId)))
                    .andExpect(status().isOk());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/" + linkedExamQId)))
                    .andExpect(status().isOk());
            linkedExamQId = null;

            // K. Xác nhận API công khai Guest KHÔNG lộ đáp án đúng cho câu hỏi mới tạo
            mockMvc.perform(get("/api/questions").param("part", "Part 5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].correctAnswer").doesNotExist())
                    .andExpect(jsonPath("$[0].explanation").doesNotExist());

        } finally {
            // Clean up cleanly so shared H2 stays deterministic for other test classes
            if (linkedExamQId != null) {
                jdbcTemplate.update("DELETE FROM exams_questions WHERE question_id = ?", linkedExamQId);
                jdbcTemplate.update("DELETE FROM questions WHERE id = ?", linkedExamQId);
            }
            if (unusedExamId != null) {
                jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", unusedExamId);
                jdbcTemplate.update("DELETE FROM exams WHERE id = ?", unusedExamId);
            }
            for (Integer qid : new Integer[]{mcqId, p2Id, spkId, wrtId}) {
                if (qid != null) {
                    jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
                }
            }
            if (stimListenId != null) {
                jdbcTemplate.update("DELETE FROM stimuli WHERE id = ?", stimListenId);
            }
        }
    }

    @Test
    @DisplayName("WP-6.3 Stimulus & Media: Upload magic-byte, serve nosniff, từ chối file giả mạo, replace có xác nhận và bảo vệ tài nguyên gốc")
    void testStimulusAndMediaManagement() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        String tag = String.valueOf(System.nanoTime());

        Integer uploadedImgId = null;
        String uploadedImgPath = null;
        Integer uploadedAudId = null;
        String uploadedAudPath = null;
        String replacedImgPath = null;
        Integer stimId = null;
        Integer qId = null;
        Integer mockAssetId = null;
        Integer recordingAssetId = null;

        try {
            // 1. Reject invalid/spoofed uploads -> 400
            MockMultipartFile spoofedJpg = new MockMultipartFile(
                    "file", "evil.jpg", "image/jpeg",
                    "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)
            );
            mockMvc.perform(multipart("/api/admin/media/upload")
                            .file(spoofedJpg)
                            .param("mediaType", "IMAGE")
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isBadRequest());

            MockMultipartFile svgUpload = new MockMultipartFile(
                    "file", "vector.svg", "image/svg+xml",
                    "<svg xmlns='http://www.w3.org/2000/svg'></svg>".getBytes(StandardCharsets.UTF_8)
            );
            mockMvc.perform(multipart("/api/admin/media/upload")
                            .file(svgUpload)
                            .param("mediaType", "IMAGE")
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isBadRequest());

            byte[] oversized = new byte[5 * 1024 * 1024 + 32];
            System.arraycopy(validJpegBytes(), 0, oversized, 0, validJpegBytes().length);
            MockMultipartFile oversizedJpg = new MockMultipartFile("file", "big.jpg", "image/jpeg", oversized);
            mockMvc.perform(multipart("/api/admin/media/upload")
                            .file(oversizedJpg)
                            .param("mediaType", "IMAGE")
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isBadRequest());

            // 2. Upload JPEG & MP3 hợp lệ -> 201 Created + serve với X-Content-Type-Options: nosniff
            MockMultipartFile realJpg = new MockMultipartFile("file", "office.jpg", "image/jpeg", validJpegBytes());
            MvcResult upImg = mockMvc.perform(multipart("/api/admin/media/upload")
                            .file(realJpg)
                            .param("mediaType", "IMAGE")
                            .param("altText", "Office photo " + tag)
                            .param("assetCode", "IMG_WP63_" + tag)
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.asset.mediaType").value("IMAGE"))
                    .andExpect(jsonPath("$.asset.filePath", containsString("/api/media/files/img_")))
                    .andReturn();
            uploadedImgId = JsonPath.read(upImg.getResponse().getContentAsString(), "$.asset.id");
            uploadedImgPath = JsonPath.read(upImg.getResponse().getContentAsString(), "$.asset.filePath");

            mockMvc.perform(get(uploadedImgPath))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(content().bytes(validJpegBytes()));

            MockMultipartFile realMp3 = new MockMultipartFile("file", "talk.mp3", "audio/mpeg", validMp3Bytes());
            MvcResult upAud = mockMvc.perform(multipart("/api/admin/media/upload")
                            .file(realMp3)
                            .param("mediaType", "AUDIO")
                            .param("assetCode", "AUD_WP63_" + tag)
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.asset.filePath", containsString("/api/media/files/aud_")))
                    .andReturn();
            uploadedAudId = JsonPath.read(upAud.getResponse().getContentAsString(), "$.asset.id");
            uploadedAudPath = JsonPath.read(upAud.getResponse().getContentAsString(), "$.asset.filePath");

            mockMvc.perform(get(uploadedAudPath))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(content().bytes(validMp3Bytes()));

            // Path traversal on /api/media/files/** -> blocked 400 or 404
            mockMvc.perform(get("/api/media/files/evil..jpg")).andExpect(status().isBadRequest());

            // 3. Tạo Stimulus Reading gắn ảnh vừa upload + JSON documentsJson -> gắn câu hỏi -> kiểm tra chặn xóa
            MvcResult stimRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/stimuli"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "stimulusCode":"STIM_R_%s",
                                      "skill":"READING",
                                      "partId":7,
                                      "stimulusType":"MULTI_PASSAGE",
                                      "title":"Quarterly Memo %s",
                                      "contentText":"Please review the attached schedule.",
                                      "imageUrl":"%s",
                                      "documentsJson":"[{\\"title\\":\\"Memo\\",\\"body\\":\\"Details\\"}]"
                                    }
                                    """.formatted(tag, tag, uploadedImgPath)))
                    .andExpect(status().isCreated())
                    .andReturn();
            stimId = JsonPath.read(stimRes.getResponse().getContentAsString(), "$.item.id");

            // Bad documentsJson -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/stimuli"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"stimulusCode\":\"STIM_BAD_" + tag + "\",\"skill\":\"READING\",\"documentsJson\":\"{not-array\"}"))
                    .andExpect(status().isBadRequest());

            // Duplicate stimulusCode -> 409
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/stimuli"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"stimulusCode\":\"STIM_R_" + tag + "\",\"skill\":\"READING\"}"))
                    .andExpect(status().isConflict());

            // Attach Question to Stimulus & Media
            MvcResult qRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP63-P7-%s",
                                      "part":"Part 7",
                                      "stimulusId":%d,
                                      "stimulusOrder":1,
                                      "imageUrl":"%s",
                                      "content":"What is stated in the memo %s?",
                                      "optionA":"Budget","optionB":"Schedule","optionC":"Travel","optionD":"Hiring",
                                      "correctAnswer":"B"
                                    }
                                    """.formatted(tag, stimId, uploadedImgPath, tag)))
                    .andExpect(status().isOk())
                    .andReturn();
            qId = JsonPath.read(qRes.getResponse().getContentAsString(), "$.id");

            // Detail Stimulus phải hiện questionCount=1 & linkedQuestions ordered
            mockMvc.perform(get("/api/admin/stimuli/" + stimId).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.item.questionCount").value(1))
                    .andExpect(jsonPath("$.item.linkedQuestions[0].id").value(qId));

            // Xóa Stimulus hoặc Media khi đang có tham chiếu -> 409 Conflict
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/stimuli/" + stimId)))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/media/" + uploadedImgId)))
                    .andExpect(status().isConflict());

            // 4. Replace Media: thiếu confirmReplace=true -> 400; có confirmReplace=true -> 200 & tự động cập nhật Stimulus + Question
            MockMultipartFile newPng = new MockMultipartFile("file", "office_v2.png", "image/png", validPngBytes());
            mockMvc.perform(multipart("/api/admin/media/" + uploadedImgId + "/replace")
                            .file(newPng)
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isBadRequest());

            MvcResult repRes = mockMvc.perform(multipart("/api/admin/media/" + uploadedImgId + "/replace")
                            .file(newPng)
                            .param("confirmReplace", "true")
                            .param("altText", "Updated PNG")
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.asset.filePath", containsString("/api/media/files/img_")))
                    .andReturn();
            replacedImgPath = JsonPath.read(repRes.getResponse().getContentAsString(), "$.asset.filePath");
            assertNotEquals(uploadedImgPath, replacedImgPath);

            // Stimulus & Question giờ trỏ sang replacedImgPath và tệp mới serve bình thường
            mockMvc.perform(get("/api/admin/stimuli/" + stimId).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.item.imageUrl").value(replacedImgPath));
            mockMvc.perform(get(replacedImgPath))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(validPngBytes()));

            // 5. Mock Test 01 asset (/media/mock01/...) & RECORDING asset -> không được replace hay delete (409)
            jdbcTemplate.update(
                    "INSERT INTO media_assets (asset_code, media_type, file_path, mime_type) VALUES (?, 'IMAGE', '/media/mock01/p1/q1.jpg', 'image/jpeg')",
                    "MOCK01_PROT_" + tag);
            mockAssetId = jdbcTemplate.queryForObject(
                    "SELECT id FROM media_assets WHERE asset_code = ?", Integer.class, "MOCK01_PROT_" + tag);

            jdbcTemplate.update(
                    "INSERT INTO media_assets (asset_code, media_type, file_path, mime_type) VALUES (?, 'RECORDING', '/api/media/recordings/rec.webm', 'audio/webm')",
                    "REC_PROT_" + tag);
            recordingAssetId = jdbcTemplate.queryForObject(
                    "SELECT id FROM media_assets WHERE asset_code = ?", Integer.class, "REC_PROT_" + tag);

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/media/" + mockAssetId)))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/media/" + recordingAssetId)))
                    .andExpect(status().isConflict());
            mockMvc.perform(multipart("/api/admin/media/" + mockAssetId + "/replace")
                            .file(newPng)
                            .param("confirmReplace", "true")
                            .session(adminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, CsrfTestSupport.fetchToken(mockMvc, adminSession)))
                    .andExpect(status().isConflict());

            // 6. Gỡ tham chiếu & xóa sạch Question -> Stimulus -> Uploaded Media
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/questions/" + qId)))
                    .andExpect(status().isOk());
            qId = null;

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/stimuli/" + stimId)))
                    .andExpect(status().isOk());
            stimId = null;

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/media/" + uploadedImgId)))
                    .andExpect(status().isOk());
            uploadedImgId = null;

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/media/" + uploadedAudId)))
                    .andExpect(status().isOk());
            uploadedAudId = null;

            // Tệp đã xóa trả 404
            mockMvc.perform(get(replacedImgPath)).andExpect(status().isNotFound());
        } finally {
            if (qId != null) jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qId);
            if (stimId != null) jdbcTemplate.update("DELETE FROM stimuli WHERE id = ?", stimId);
            for (Integer aid : new Integer[]{uploadedImgId, uploadedAudId, mockAssetId, recordingAssetId}) {
                if (aid != null) jdbcTemplate.update("DELETE FROM media_assets WHERE id = ?", aid);
            }
            deleteUploadedFileIfManaged(uploadedImgPath, "IMAGE");
            deleteUploadedFileIfManaged(replacedImgPath, "IMAGE");
            deleteUploadedFileIfManaged(uploadedAudPath, "AUDIO");
        }
    }

    @Test
    @DisplayName("WP-6.3 Categories CRUD: Part/Topic/Level lifecycle, Part-Skill coherence và bảo vệ xóa 409")
    void testCategoriesCrudAndIntegrity() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        String tag = String.valueOf(System.nanoTime());

        Integer createdPartId = null;
        Integer createdTopicId = null;
        Integer createdLevelId = null;

        try {
            // 1. GET lists với usage counts
            mockMvc.perform(get("/api/admin/parts").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(9)));

            // 2. Part-Skill coherence validation
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/parts"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"Part 2\",\"name\":\"Invalid\",\"skill\":\"SPEAKING\"}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/parts"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"Part 5\",\"name\":\"Dup Part\",\"skill\":\"READING\"}"))
                    .andExpect(status().isConflict());

            // Đổi kỹ năng Part 5 chuẩn sang SPEAKING -> bị chặn 400 (Part-Skill coherence)
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/parts/5"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"skill\":\"SPEAKING\"}"))
                    .andExpect(status().isBadRequest());

            // 3. Create / Update / Delete Part custom chưa dùng
            MvcResult partRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/parts"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "code":"Custom Part %s",
                                      "name":"Custom Business Listening %s",
                                      "skill":"LISTENING",
                                      "defaultQuestionCount":5,
                                      "sortOrder":99,
                                      "description":"Extra drill"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isCreated())
                    .andReturn();
            createdPartId = JsonPath.read(partRes.getResponse().getContentAsString(), "$.item.id");

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/parts/" + createdPartId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Renamed Part " + tag + "\",\"defaultQuestionCount\":6}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.item.name").value("Renamed Part " + tag));

            // Xóa Part 5 đang có câu hỏi -> 409; xóa Part custom -> 200
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/parts/5")))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/parts/" + createdPartId)))
                    .andExpect(status().isOk());
            createdPartId = null;

            // 4. Topic CRUD & duplicate/reference guard
            MvcResult topRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/topics"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Logistics " + tag + "\",\"description\":\"Supply chain\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            createdTopicId = JsonPath.read(topRes.getResponse().getContentAsString(), "$.item.id");

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/topics"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Logistics " + tag + "\"}"))
                    .andExpect(status().isConflict());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/topics/" + createdTopicId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Logistics Updated " + tag + "\"}"))
                    .andExpect(status().isOk());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/topics/1")))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/topics/" + createdTopicId)))
                    .andExpect(status().isOk());
            createdTopicId = null;

            // 5. Level CRUD & duplicate/reference guard
            MvcResult lvlRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/levels"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Mastery " + tag + "\",\"sortOrder\":10,\"description\":\"900+\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            createdLevelId = JsonPath.read(lvlRes.getResponse().getContentAsString(), "$.item.id");

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/levels"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Mastery " + tag + "\"}"))
                    .andExpect(status().isConflict());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/levels/" + createdLevelId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Mastery Edited " + tag + "\",\"sortOrder\":12}"))
                    .andExpect(status().isOk());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/levels/2")))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/levels/" + createdLevelId)))
                    .andExpect(status().isOk());
            createdLevelId = null;

            // 404 checks
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/topics/999999")))
                    .andExpect(status().isNotFound());
        } finally {
            if (createdPartId != null) jdbcTemplate.update("DELETE FROM parts WHERE id = ?", createdPartId);
            if (createdTopicId != null) jdbcTemplate.update("DELETE FROM topics WHERE id = ?", createdTopicId);
            if (createdLevelId != null) jdbcTemplate.update("DELETE FROM levels WHERE id = ?", createdLevelId);
        }
    }
}
