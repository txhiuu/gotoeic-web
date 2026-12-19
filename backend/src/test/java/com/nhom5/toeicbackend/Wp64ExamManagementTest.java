package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class Wp64ExamManagementTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession loginAs(String email, String password) throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, email, password);
    }

    @Test
    @DisplayName("WP-6.4 Auth & CSRF: Guest/STUDENT bị chặn 403 trên /api/admin/exams/** và mọi mutation yêu cầu X-CSRF-TOKEN")
    void testAuthorizationAndCsrfProtection() throws Exception {
        String createPayload = "{\"examCode\":\"AUTH_CHK_01\",\"title\":\"Auth Check Exam\",\"durationMinutes\":60}";

        // 1. Guest -> 403 trên toàn bộ endpoint /api/admin/exams**
        mockMvc.perform(get("/api/admin/exams")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1/preview")).andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/admin/exams"))
                        .contentType(MediaType.APPLICATION_JSON).content(createPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, put("/api/admin/exams/1/sections"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sections\":[]}"))
                .andExpect(status().isForbidden());

        // 2. STUDENT đã đăng nhập + CSRF hợp lệ -> vẫn bị chặn 403 bởi AdminInterceptor
        MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
        mockMvc.perform(get("/api/admin/exams").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1/preview").session(studentSession)).andExpect(status().isForbidden());

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/admin/exams"))
                        .contentType(MediaType.APPLICATION_JSON).content(createPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, put("/api/admin/exams/1/sections"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sections\":[]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/admin/exams/1/questions"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"questionIds\":[1]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, put("/api/admin/exams/1/questions/order"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"questionIds\":[1,2]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, patch("/api/admin/exams/1/visibility"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, delete("/api/admin/exams/1")))
                .andExpect(status().isForbidden());

        // 3. ADMIN thiếu hoặc sai CSRF token -> 403 trên POST/PUT/PATCH/DELETE
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        mockMvc.perform(get("/api/admin/exams").session(adminSession)).andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/exams")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content(createPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/admin/exams/1")
                        .session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "bad-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Bad\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/exams/1/visibility")
                        .session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "bad-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":true}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/exams/1")
                        .session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "bad-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("WP-6.4 Full Workflow: Tạo nháp, Sections 4 kỹ năng, nhặt & sắp xếp câu hỏi, Stimulus, Rollback giao dịch, Publish/Unpublish & Xóa an toàn")
    void testExamCompositionSectionsVisibilityAndRollback() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");
        MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
        String tag = String.valueOf(System.nanoTime());

        Integer stimReadId = null;
        Integer qRead1 = null;
        Integer qRead2 = null;
        Integer qListen = null;
        Integer qSpeak = null;
        Integer qWrite = null;
        Integer draftExamId = null;
        Integer secondaryExamId = null;

        try {
            // A. Tạo dữ liệu Ngân hàng câu hỏi WP-6.3 (Stimulus Reading + 2 câu Reading + 1 Listening + 1 Speaking + 1 Writing)
            MvcResult stimRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/stimuli"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "stimulusCode":"WP64_STIM_%s",
                                      "skill":"READING",
                                      "partId":7,
                                      "stimulusType":"PASSAGE",
                                      "title":"Office Relocation Notice %s",
                                      "contentText":"The headquarters will relocate to Floor 8 on May 1."
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isCreated())
                    .andReturn();
            stimReadId = JsonPath.read(stimRes.getResponse().getContentAsString(), "$.item.id");

            MvcResult r1 = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP64-R1-%s","part":"Part 7","stimulusId":%d,"stimulusOrder":1,
                                      "content":"When does the move occur %s?","optionA":"May 1","optionB":"June 1","optionC":"July 1","optionD":"August 1",
                                      "correctAnswer":"A","explanation":"Text says May 1"
                                    }
                                    """.formatted(tag, stimReadId, tag)))
                    .andExpect(status().isOk()).andReturn();
            qRead1 = JsonPath.read(r1.getResponse().getContentAsString(), "$.id");

            MvcResult r2 = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP64-R2-%s","part":"Part 7","stimulusId":%d,"stimulusOrder":2,
                                      "content":"Which floor will be used %s?","optionA":"Floor 5","optionB":"Floor 8","optionC":"Floor 9","optionD":"Floor 2",
                                      "correctAnswer":"B","explanation":"Floor 8"
                                    }
                                    """.formatted(tag, stimReadId, tag)))
                    .andExpect(status().isOk()).andReturn();
            qRead2 = JsonPath.read(r2.getResponse().getContentAsString(), "$.id");

            MvcResult l1 = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP64-L1-%s","part":"Part 2",
                                      "content":"Where is the conference room %s?","optionA":"Down the hall.","optionB":"Yes, at 3.","optionC":"Mr. Kim booked it.",
                                      "correctAnswer":"A","explanation":"Where -> location"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk()).andReturn();
            qListen = JsonPath.read(l1.getResponse().getContentAsString(), "$.id");

            MvcResult spkRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP64-S1-%s","part":"Speaking","questionType":"SPEAKING",
                                      "taskNumber":11,"prepSeconds":30,"responseSeconds":60,
                                      "content":"Describe a productive workplace %s.",
                                      "sampleAnswer":"Quiet spaces help employees concentrate.",
                                      "rubric":"Fluency and coherence"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk()).andReturn();
            qSpeak = JsonPath.read(spkRes.getResponse().getContentAsString(), "$.id");

            MvcResult wrtRes = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "questionCode":"WP64-W1-%s","part":"Writing","questionType":"WRITING",
                                      "taskNumber":8,"responseSeconds":1800,
                                      "content":"Write an email response %s.",
                                      "sampleAnswer":"Dear Team, thank you for the update.",
                                      "rubric":"Completeness and tone"
                                    }
                                    """.formatted(tag, tag)))
                    .andExpect(status().isOk()).andReturn();
            qWrite = JsonPath.read(wrtRes.getResponse().getContentAsString(), "$.id");

            // B. Tạo đề thi mới qua /api/admin/exams -> 201 Created, isPublic=false mặc định, createdBy=1 từ Session
            String examCode = "WP64_EXAM_" + tag;
            MvcResult exCreate = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examCode":"%s",
                                      "title":"Custom 4-Skill Exam %s",
                                      "description":"Draft exam",
                                      "durationMinutes":120,
                                      "createdBy":999
                                    }
                                    """.formatted(examCode, tag)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.exam.examCode").value(examCode))
                    .andExpect(jsonPath("$.exam.isPublic").value(false))
                    .andExpect(jsonPath("$.exam.createdBy").value(1))
                    .andReturn();
            draftExamId = JsonPath.read(exCreate.getResponse().getContentAsString(), "$.exam.id");

            // Không thể công khai đề trống 0 câu -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/" + draftExamId + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isPublic\":true}"))
                    .andExpect(status().isBadRequest());

            // Không thể tạo đề trùng examCode -> 409; và tạo với questionId lỗi phải rollback luôn bản ghi exams
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examCode\":\"" + examCode + "\",\"title\":\"Dup\",\"durationMinutes\":60}"))
                    .andExpect(status().isConflict());

            String rollbackCode = "WP64_RB_" + tag;
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examCode":"%s",
                                      "title":"Should Rollback",
                                      "durationMinutes":60,
                                      "questionIds":[%d, 999999]
                                    }
                                    """.formatted(rollbackCode, qRead1)))
                    .andExpect(status().isBadRequest());
            assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exams WHERE exam_code = ?", Integer.class, rollbackCode));

            // C. Private exam KHÔNG xuất hiện trên GET /api/exams và bị chặn trên API học viên
            mockMvc.perform(get("/api/exams"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", not(hasItem(draftExamId))));
            mockMvc.perform(get("/api/exams/" + draftExamId)).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/exam/info/" + draftExamId)).andExpect(status().isNotFound());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/practice/start"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":" + draftExamId + "}"))
                    .andExpect(status().isNotFound());

            // Nhưng Admin Preview cho bản nháp vẫn hoạt động VÀ ẩn hoàn toàn đáp án đúng + lời giải
            mockMvc.perform(get("/api/admin/exams/" + draftExamId + "/preview").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.examCode").value(examCode))
                    .andExpect(jsonPath("$.isPublic").value(false));

            // D. Cấu hình 4 Sections (độc lập duration với tổng 120) + kiểm tra validation Section lỗi
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId + "/sections"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"sections\":[{\"skill\":\"INVALID\",\"title\":\"Bad\",\"durationMinutes\":45,\"sortOrder\":1}]}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId + "/sections"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"sections\":[{\"skill\":\"LISTENING\",\"title\":\"Bad Dur\",\"durationMinutes\":0,\"sortOrder\":1}]}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId + "/sections"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"sections\":[{\"skill\":\"LISTENING\",\"title\":\"L1\",\"durationMinutes\":45,\"sortOrder\":1},{\"skill\":\"READING\",\"title\":\"R1\",\"durationMinutes\":75,\"sortOrder\":1}]}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId + "/sections"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "sections":[
                                        {"skill":"LISTENING","title":"Listening","durationMinutes":45,"sortOrder":1},
                                        {"skill":"READING","title":"Reading","durationMinutes":75,"sortOrder":2},
                                        {"skill":"SPEAKING","title":"Speaking","durationMinutes":20,"sortOrder":3},
                                        {"skill":"WRITING","title":"Writing","durationMinutes":60,"sortOrder":4}
                                      ]
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.durationMinutes").value(120))
                    .andExpect(jsonPath("$.exam.sections", hasSize(4)));

            // E. Nhặt câu hỏi vào đề + từ chối trùng + từ chối nonexistent + S&W phi-MCQ + Stimulus intact
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams/" + draftExamId + "/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionIds\":[" + qRead1 + "," + qRead2 + "," + qListen + "," + qSpeak + "," + qWrite + "]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.questionCount").value(5));

            // Thêm trùng -> 409; thêm không tồn tại -> 400
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams/" + draftExamId + "/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionIds\":[" + qRead1 + "]}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams/" + draftExamId + "/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionIds\":[999999]}"))
                    .andExpect(status().isBadRequest());

            // F. Sắp xếp lại thứ tự (Listening -> Reading1 -> Reading2 -> Speaking -> Writing) + kiểm tra Rollback khi thất bại
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId + "/questions/order"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionIds\":[" + qListen + "," + qRead1 + "," + qRead2 + "," + qSpeak + "," + qWrite + "]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.questions[0].id").value(qListen))
                    .andExpect(jsonPath("$.exam.questions[1].id").value(qRead1))
                    .andExpect(jsonPath("$.exam.questions[1].orderIndex").value(2))
                    .andExpect(jsonPath("$.exam.questions[3].questionType").value("SPEAKING"))
                    .andExpect(jsonPath("$.exam.questions[3].correctAnswer").value(nullValue()));

            // Cố tình gửi danh sách reorder lỗi chứa 999999 -> 400 VÀ thứ tự cũ 5 câu vẫn nguyên vẹn
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId + "/questions/order"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionIds\":[" + qWrite + ",999999]}"))
                    .andExpect(status().isBadRequest());
            List<Integer> currentOrder = jdbcTemplate.queryForList(
                    "SELECT question_id FROM exams_questions WHERE exam_id = ? ORDER BY order_index ASC",
                    Integer.class, draftExamId);
            assertEquals(List.of(qListen, qRead1, qRead2, qSpeak, qWrite), currentOrder);

            // Gỡ 1 câu và kiểm tra order_index dồn liên tiếp 1..4 rồi thêm lại
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession,
                            delete("/api/admin/exams/" + draftExamId + "/questions/" + qWrite)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.questionCount").value(4));
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession,
                            post("/api/admin/exams/" + draftExamId + "/questions"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionIds\":[" + qWrite + "]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.questionCount").value(5));

            // Sửa metadata bảo toàn nguyên liên kết câu hỏi và sections
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + draftExamId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Updated 4-Skill Exam " + tag + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.examCode").value(examCode))
                    .andExpect(jsonPath("$.exam.questionCount").value(5))
                    .andExpect(jsonPath("$.exam.sections", hasSize(4)));

            // G. Công khai đề -> GET /api/exams và /api/exams/{id} hiển thị nhưng vẫn ẩn correctAnswer/explanation
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession,
                            patch("/api/admin/exams/" + draftExamId + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isPublic\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.isPublic").value(true));

            mockMvc.perform(get("/api/exams"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(draftExamId)));
            mockMvc.perform(get("/api/exams/" + draftExamId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.stimuli", hasSize(1)))
                    .andExpect(jsonPath("$.questions", hasSize(5)))
                    .andExpect(jsonPath("$.questions[1].stimulusId").value(stimReadId))
                    .andExpect(jsonPath("$.questions[1].stimulusOrder").value(1))
                    .andExpect(jsonPath("$.questions[1].correctAnswer").doesNotExist())
                    .andExpect(jsonPath("$.questions[1].explanation").doesNotExist());

            // Admin Preview cũng ẩn correctAnswer/explanation
            mockMvc.perform(get("/api/admin/exams/" + draftExamId + "/preview").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questions[1].correctAnswer").doesNotExist())
                    .andExpect(jsonPath("$.questions[1].explanation").doesNotExist());

            // Lọc & phân trang Admin DB
            mockMvc.perform(get("/api/admin/exams")
                            .param("search", examCode)
                            .param("isPublic", "true")
                            .param("skill", "SPEAKING")
                            .session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Total-Count", "1"))
                    .andExpect(jsonPath("$.items[0].id").value(draftExamId));

            // 404 cho ID không tồn tại
            mockMvc.perform(get("/api/admin/exams/999999").session(adminSession)).andExpect(status().isNotFound());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/999999")))
                    .andExpect(status().isNotFound());

            // Tái sử dụng cùng câu hỏi qRead1 ở một đề thứ hai (không nhân bản bản ghi questions)
            MvcResult ex2 = mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "examCode":"WP64_EX2_%s",
                                      "title":"Reuse Question Exam %s",
                                      "durationMinutes":45,
                                      "questionIds":[%d]
                                    }
                                    """.formatted(tag, tag, qRead1)))
                    .andExpect(status().isCreated())
                    .andReturn();
            secondaryExamId = JsonPath.read(ex2.getResponse().getContentAsString(), "$.exam.id");

            // H. Ẩn đề rồi xóa đề draft + xóa đề thứ 2 -> ngân hàng câu hỏi & Stimulus vẫn còn nguyên
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession,
                            patch("/api/admin/exams/" + draftExamId + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isPublic\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.isPublic").value(false));
            mockMvc.perform(get("/api/exams/" + draftExamId)).andExpect(status().isNotFound());

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/" + draftExamId)))
                    .andExpect(status().isOk());
            draftExamId = null;

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/" + secondaryExamId)))
                    .andExpect(status().isOk());
            secondaryExamId = null;

            assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions WHERE id = ?", Integer.class, qRead1));
            assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stimuli WHERE id = ?", Integer.class, stimReadId));

        } finally {
            if (draftExamId != null) {
                jdbcTemplate.update("DELETE FROM exam_sections WHERE exam_id = ?", draftExamId);
                jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", draftExamId);
                jdbcTemplate.update("DELETE FROM exams WHERE id = ?", draftExamId);
            }
            if (secondaryExamId != null) {
                jdbcTemplate.update("DELETE FROM exam_sections WHERE exam_id = ?", secondaryExamId);
                jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", secondaryExamId);
                jdbcTemplate.update("DELETE FROM exams WHERE id = ?", secondaryExamId);
            }
            for (Integer qid : new Integer[]{qRead1, qRead2, qListen, qSpeak, qWrite}) {
                if (qid != null) {
                    jdbcTemplate.update("DELETE FROM exams_questions WHERE question_id = ?", qid);
                    jdbcTemplate.update("DELETE FROM questions WHERE id = ?", qid);
                }
            }
            if (stimReadId != null) {
                jdbcTemplate.update("DELETE FROM stimuli WHERE id = ?", stimReadId);
            }
        }
    }

    @Test
    @DisplayName("WP-6.4 Historical & Mock Test 01 Safety: Chặn sửa cấu trúc/xóa đề đã thi (409) và bảo vệ tuyệt đối GOTOEIC_MOCK_TEST_01")
    void testHistoricalSafetyAndMockTest01Protection() throws Exception {
        MockHttpSession adminSession = loginAs("admin@gmail.com", "123456");

        // 1. Exam 1 trong data.sql đã có exam_results & user_exam_details -> mọi thay đổi cấu trúc/xóa phải trả 409
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/1/sections"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sections\":[{\"skill\":\"READING\",\"title\":\"Reading\",\"durationMinutes\":75,\"sortOrder\":1}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("dữ liệu bài làm")));

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams/1/questions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionIds\":[2]}"))
                .andExpect(status().isConflict());

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/1/questions/1")))
                .andExpect(status().isConflict());

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/1/questions/order"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionIds\":[2,1]}"))
                .andExpect(status().isConflict());

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/1")))
                .andExpect(status().isConflict());

        // Chỉnh sửa metadata an toàn của đề không phải Mock Test 01 vẫn giữ nguyên user_exam_details & exam_results
        String originalTitle = jdbcTemplate.queryForObject("SELECT title FROM exams WHERE id = 1", String.class);
        try {
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/1"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examCode\":\"LEGACY_EXAM_01\",\"title\":\"" + originalTitle + " Edited\",\"durationMinutes\":120}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exam.questionCount").value(2));

            // Ẩn rồi mở lại đề đã có lịch sử nộp -> user_exam_details & history của student vẫn đọc được nguyên vẹn
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/1/visibility"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":false}"))
                    .andExpect(status().isOk());

            Integer expectedHistoryCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class);
            MockHttpSession studentSession = loginAs("student@gmail.com", "123456");
            mockMvc.perform(get("/api/history").param("userId", "2").session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.history", hasSize(expectedHistoryCount)))
                    .andExpect(jsonPath("$.history[*].id", hasItem(1)));
            mockMvc.perform(get("/api/history/1/details").session(studentSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.details", hasSize(2)));
        } finally {
            jdbcTemplate.update("UPDATE exams SET title = ?, exam_code = NULL, is_public = TRUE WHERE id = 1", originalTitle);
        }

        // 2. Bảo vệ tuyệt đối GOTOEIC_MOCK_TEST_01 trên cả AdminExamController lẫn legacy ExamController
        Integer mockId = null;
        try {
            jdbcTemplate.update(
                    "INSERT INTO exams (title, description, duration_minutes, is_public, exam_code) VALUES (?, ?, 120, TRUE, 'GOTOEIC_MOCK_TEST_01')",
                    "GoToeic Mock Test Protected", "Protected Fixture"
            );
            mockId = jdbcTemplate.queryForObject(
                    "SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'", Integer.class);
            assertNotNull(mockId);

            // Không được tạo thêm bản ghi dùng mã GOTOEIC_MOCK_TEST_01
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examCode\":\"GOTOEIC_MOCK_TEST_01\",\"title\":\"Spoof\",\"durationMinutes\":120}"))
                    .andExpect(status().isConflict());

            // Mọi thao tác sửa/ẩn/sections/composition/order/xóa đều bị chặn 409
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + mockId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Tamper\"}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/exams/" + mockId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Tamper\",\"durationMinutes\":60}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/admin/exams/" + mockId + "/visibility"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":false}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + mockId + "/sections"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"sections\":[]}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/admin/exams/" + mockId + "/questions"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"questionIds\":[1]}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, put("/api/admin/exams/" + mockId + "/questions/order"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"questionIds\":[]}"))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/admin/exams/" + mockId)))
                    .andExpect(status().isConflict());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, delete("/api/exams/" + mockId)))
                    .andExpect(status().isConflict());

            // Verify metadata & isPublic remained untouched
            assertTrue(Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                    "SELECT is_public FROM exams WHERE id = ?", Boolean.class, mockId)));
            assertEquals("GoToeic Mock Test Protected", jdbcTemplate.queryForObject(
                    "SELECT title FROM exams WHERE id = ?", String.class, mockId));
        } finally {
            if (mockId != null) {
                jdbcTemplate.update("DELETE FROM exams WHERE id = ?", mockId);
            }
        }
    }
}
