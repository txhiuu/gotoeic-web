package com.nhom5.toeicbackend;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử tích hợp cho WP-6.1 – Admin Dashboard & Authorization:
 * - Guest bị chặn khỏi toàn bộ Admin API & giữ nguyên public GET APIs
 * - STUDENT bị từ chối 403 trên Admin API nhưng vẫn dùng được learner APIs
 * - Chống client giả mạo role / tham số
 * - ADMIN truy cập được /api/admin/statistics (khớp DB thật), /api/admin/questions, /api/admin/exams/{id}
 * - Mutating Admin APIs vẫn bắt buộc X-CSRF-TOKEN hợp lệ
 * - Logout ADMIN thu hồi quyền truy cập ngay lập tức
 * - Toàn bộ route Admin React Router forward về /index.html
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp61AdminDashboardAuthTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("WP61-01: Guest bị chặn 403 trên mọi Admin API và giữ nguyên public GET APIs không lộ đáp án")
    void testGuestBlockedFromAdminApisAndPublicApisRemainAccessible() throws Exception {
        String examPayload = "{\"title\":\"Guest Attempt Exam\",\"description\":\"Test\",\"durationMinutes\":60}";
        String questionPayload = "{\"examId\":1,\"content\":\"Guest Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\",\"part\":\"Part 5\"}";

        // Admin APIs (đọc & ghi) đều trả 403 cho Guest
        mockMvc.perform(get("/api/admin/statistics")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions/1")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users")).andExpect(status().isForbidden());

        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/exams"))
                        .contentType(MediaType.APPLICATION_JSON).content(examPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, put("/api/exams/1"))
                        .contentType(MediaType.APPLICATION_JSON).content(examPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, delete("/api/exams/1")))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/questions"))
                        .contentType(MediaType.APPLICATION_JSON).content(questionPayload))
                .andExpect(status().isForbidden());

        // Public GET APIs vẫn hoạt động và không lộ correctAnswer
        mockMvc.perform(get("/api/exams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))));
        mockMvc.perform(get("/api/exams/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist());
        mockMvc.perform(get("/api/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].correctAnswer").doesNotExist());
        mockMvc.perform(get("/api/categories/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty());
    }

    @Test
    @DisplayName("WP61-02: STUDENT bị từ chối 403 ở Admin APIs kể cả khi gửi tham số giả mạo, nhưng vẫn dùng được learner APIs")
    void testStudentForbiddenOnAdminApisWhileLearnerApisWork() throws Exception {
        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");

        mockMvc.perform(get("/api/auth/me").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        // Bị chặn toàn bộ Admin endpoints (kể cả truyền query giả mạo role=ADMIN)
        mockMvc.perform(get("/api/admin/statistics").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/statistics?role=ADMIN&admin=true").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions/1").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").session(studentSession))
                .andExpect(status().isForbidden());

        String examPayload = "{\"title\":\"Student Spoof Exam\",\"description\":\"Test\",\"durationMinutes\":60}";
        String questionPayload = "{\"examId\":1,\"content\":\"Student Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\",\"part\":\"Part 5\"}";
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/exams"))
                        .contentType(MediaType.APPLICATION_JSON).content(examPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, put("/api/exams/1"))
                        .contentType(MediaType.APPLICATION_JSON).content(examPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, delete("/api/exams/1")))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, post("/api/questions"))
                        .contentType(MediaType.APPLICATION_JSON).content(questionPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, put("/api/questions/1"))
                        .contentType(MediaType.APPLICATION_JSON).content(questionPayload))
                .andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, delete("/api/questions/1")))
                .andExpect(status().isForbidden());

        // API dành cho học viên vẫn hoạt động bình thường
        mockMvc.perform(get("/api/exams").session(studentSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/questions").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].correctAnswer").doesNotExist());
        mockMvc.perform(get("/api/auth/profile").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        mockMvc.perform(get("/api/history").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("WP61-03: ADMIN đọc được thống kê DB thật + nội dung Admin và vẫn phải qua kiểm tra CSRF khi ghi")
    void testAdminDashboardDataMatchesDatabaseAndMutatingRequestsRequireCsrf() throws Exception {
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

        long expectedUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Long.class);
        long expectedQuestions = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM questions", Long.class);
        long expectedExams = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM exams", Long.class);

        mockMvc.perform(get("/api/auth/me").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.fullName").isNotEmpty());

        mockMvc.perform(get("/api/admin/statistics").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(expectedUsers))
                .andExpect(jsonPath("$.totalQuestions").value(expectedQuestions))
                .andExpect(jsonPath("$.totalExams").value(expectedExams));

        mockMvc.perform(get("/api/admin/questions").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].correctAnswer").isNotEmpty());

        mockMvc.perform(get("/api/admin/exams/1").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].correctAnswer").isNotEmpty());

        // Dù là ADMIN session, thiếu hoặc sai X-CSRF-TOKEN vẫn bị chặn 403
        String examPayload = "{\"title\":\"Missing Csrf Exam\",\"description\":\"Test\",\"durationMinutes\":60}";
        mockMvc.perform(post("/api/exams").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content(examPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));

        String questionPayload = "{\"examId\":1,\"content\":\"Bad Csrf Q\",\"optionA\":\"A\",\"optionB\":\"B\",\"optionC\":\"C\",\"optionD\":\"D\",\"correctAnswer\":\"A\",\"part\":\"Part 5\"}";
        mockMvc.perform(post("/api/questions").session(adminSession)
                        .header(CsrfTestSupport.CSRF_HEADER, "invalid-csrf-token-value")
                        .contentType(MediaType.APPLICATION_JSON).content(questionPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.csrfError").value(true));
    }

    @Test
    @DisplayName("WP61-04: Đăng xuất ADMIN vô hiệu hóa HttpSession và thu hồi ngay quyền truy cập Dashboard & Admin API")
    void testAdminLogoutRevokesDashboardAndAdminAccessImmediately() throws Exception {
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

        mockMvc.perform(get("/api/admin/statistics").session(adminSession))
                .andExpect(status().isOk());

        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, post("/api/auth/logout")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/auth/me").session(adminSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/statistics").session(adminSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/questions").session(adminSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/exams/1").session(adminSession))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("WP61-05: Tất cả route điều hướng Admin React Router đều forward về /index.html")
    void testAdminSpaRoutesForwardToIndexHtml() throws Exception {
        for (String route : new String[]{
                "/admin",
                "/admin/login",
                "/admin/questions",
                "/admin/exams",
                "/admin/speaking-writing",
                "/admin/users",
                "/admin/categories",
                "/admin/import-export"
        }) {
            mockMvc.perform(get(route))
                    .andExpect(status().isOk())
                    .andExpect(forwardedUrl("/index.html"));
        }
    }
}
