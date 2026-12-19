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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm thử API lịch sử làm bài GET /api/history (ExamResultController)
 * và xác nhận POST /api/history đã bị chặn để ngăn client tự ghi điểm (WP-B).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExamResultControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession loginStudent() throws Exception {
        return CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
    }

    private org.springframework.test.web.servlet.ResultActions postHistory(MockHttpSession session, String json) throws Exception {
        return mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/history"))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private org.springframework.test.web.servlet.ResultActions postSubmit(MockHttpSession session, String json) throws Exception {
        return mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, session, post("/api/exam/submit"))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    @DisplayName("TC_HIS_01: POST /api/history bị từ chối (405); lịch sử hợp lệ tạo qua POST /api/exam/submit hiển thị ở GET /api/history")
    void testLuuVaXemLichSu() throws Exception {
        MockHttpSession session = loginStudent();
        int countBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class);

        postHistory(session, """
                {"userId": 2, "examId": 1, "totalCorrect": 2, "totalQuestions": 2, "score": 10.0}
                """)
                .andExpect(status().isMethodNotAllowed());

        assertEquals(countBefore, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE user_id = 2", Integer.class));

        MvcResult submitRes = postSubmit(session, """
                {"examId": 1, "answers": {"1": "A", "2": "C"}}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.score").value(5.0))
                .andReturn();

        Integer resultId = ((Number) JsonPath.read(submitRes.getResponse().getContentAsString(), "$.resultId")).intValue();
        try {
            mockMvc.perform(get("/api/history").session(session).param("userId", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.history[0].id").value(resultId))
                    .andExpect(jsonPath("$.history[0].score").value(5.0))
                    .andExpect(jsonPath("$.history[0].totalCorrect").value(1))
                    .andExpect(jsonPath("$.history[0].examTitle").value("De thi thu TOEIC Full Test 01"));
        } finally {
            jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", resultId);
        }
    }

    @Test
    @DisplayName("TC_HIS_02: Client không thể giả mạo score trên POST /api/exam/submit -> Backend tự chấm từ đáp án DB")
    void testTuTinhDiem() throws Exception {
        MockHttpSession session = loginStudent();
        MvcResult submitRes = postSubmit(session, """
                {"examId": "1", "answers": {"1": "A", "2": "C"}, "score": 10.0, "totalCorrect": 2, "totalQuestions": 2}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(5.0))
                .andExpect(jsonPath("$.totalCorrect").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(2))
                .andReturn();

        Integer resultId = ((Number) JsonPath.read(submitRes.getResponse().getContentAsString(), "$.resultId")).intValue();
        jdbcTemplate.update("DELETE FROM exam_results WHERE id = ?", resultId);
    }

    @Test
    @DisplayName("TC_HIS_03: Dữ liệu nộp bài không hợp lệ trên POST /api/exam/submit -> 400")
    void testDuLieuKhongHopLe() throws Exception {
        MockHttpSession session = loginStudent();
        postSubmit(session, "{\"examId\": 1}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        postSubmit(session, "{\"examId\": 1, \"answers\": {\"1\": \"E\"}}")
                .andExpect(status().isBadRequest());
        postSubmit(session, "{\"examId\": 1, \"answers\": {\"1\": \"A\"}, \"durationSeconds\": -5}")
                .andExpect(status().isBadRequest());
        postSubmit(session, "{\"examId\": 1, \"answers\": {\"1\": \"A\"}, \"questionIds\": \"1,2\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC_HIS_04: userId khác / examId hoặc id lịch sử không tồn tại -> 403 / 404")
    void testKhongTonTai() throws Exception {
        MockHttpSession session = loginStudent();
        postSubmit(session, "{\"userId\": 999, \"examId\": 1, \"answers\": {\"1\": \"A\"}}")
                .andExpect(status().isForbidden());
        postSubmit(session, "{\"examId\": 999, \"answers\": {\"1\": \"A\"}}")
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/history").session(session).param("userId", "999"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/history/999999").session(session)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("TC_HIS_05: GET /api/history/{id} và /details trả về chi tiết bản ghi mẫu")
    void testXemChiTiet() throws Exception {
        MockHttpSession session = loginStudent();
        mockMvc.perform(get("/api/history/1").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(1))
                .andExpect(jsonPath("$.result.userId").value(2))
                .andExpect(jsonPath("$.result.examTitle").value("De thi thu TOEIC Full Test 01"));

        mockMvc.perform(get("/api/history/1/details").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(1))
                .andExpect(jsonPath("$.details").isArray());
    }
}
