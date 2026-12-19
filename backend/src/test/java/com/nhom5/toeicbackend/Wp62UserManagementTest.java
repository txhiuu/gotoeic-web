package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import com.nhom5.toeicbackend.dao.UserDAO;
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

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bộ kiểm thử tích hợp cho WP-6.2 – User Management:
 * - Phân quyền (Guest / STUDENT bị chặn 403, ADMIN được phép)
 * - Danh sách người dùng: tìm kiếm theo email / họ tên, lọc role / trạng thái, phân trang, empty results
 * - Chi tiết người dùng: hồ sơ an toàn, 404 khi không tồn tại, 400 ID lỗi, tuyệt đối không lộ password / resetToken
 * - Khóa / mở khóa tài khoản (isActive), chặn tự khóa, chặn khóa Admin hoạt động cuối cùng (kể cả đồng thời)
 * - Bảo vệ CSRF X-CSRF-TOKEN trên PATCH /api/users/{id}/status
 */
@SpringBootTest
@AutoConfigureMockMvc
class Wp62UserManagementTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserDAO userDAO;

    private int createTempUser(String prefix, String fullName, String role, boolean isActive) {
        String email = prefix + "_" + System.nanoTime() + "@gmail.com";
        jdbcTemplate.update(
                "INSERT INTO users (email, password, full_name, role, is_active, created_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                email, "MatKhauTest123", fullName, role, isActive
        );
        Integer id = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Integer.class, email);
        assertNotNull(id);
        return id;
    }

    private void cleanupUserById(int userId) {
        String email = jdbcTemplate.query(
                "SELECT email FROM users WHERE id = ?",
                rs -> rs.next() ? rs.getString("email") : null,
                userId
        );
        if (email != null) {
            jdbcTemplate.update("DELETE FROM login_attempts WHERE email = ?", email);
        }
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    @DisplayName("WP62-01: Guest và STUDENT bị chặn 403 khỏi danh sách, chi tiết và cập nhật trạng thái user; ADMIN truy cập thành công")
    void testUserManagementAuthorization() throws Exception {
        MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, "student@gmail.com", "123456");
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

        // Guest blocked
        mockMvc.perform(get("/api/users")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/2")).andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, patch("/api/users/2/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isForbidden());

        // STUDENT blocked
        mockMvc.perform(get("/api/users").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/2").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, studentSession, patch("/api/users/2/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isForbidden());

        // ADMIN allowed
        mockMvc.perform(get("/api/users").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.items", hasSize(greaterThanOrEqualTo(4))))
                .andExpect(jsonPath("$.summary.totalUsers", greaterThanOrEqualTo(4)));
    }

    @Test
    @DisplayName("WP62-02: Tìm kiếm theo email/họ tên, lọc role/trạng thái, phân trang và xử lý kết quả rỗng")
    void testSearchFilterPaginationAndEmptyResults() throws Exception {
        int u1 = createTempUser("wp62_alpha", "Tran Minh Alpha", "STUDENT", true);
        int u2 = createTempUser("wp62_beta", "Le Thi Beta", "STUDENT", false);
        int u3 = createTempUser("wp62_admin2", "Pham Quan Tri Hai", "ADMIN", true);

        try {
            MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

            // Search by email
            mockMvc.perform(get("/api/users").session(adminSession)
                            .param("search", "wp62_alpha"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(1))
                    .andExpect(jsonPath("$.items[0].id").value(u1));

            // Search by full name (case-insensitive)
            mockMvc.perform(get("/api/users").session(adminSession)
                            .param("search", "pham quan tri hai"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(1))
                    .andExpect(jsonPath("$.items[0].id").value(u3))
                    .andExpect(jsonPath("$.items[0].role").value("ADMIN"));

            // Filter by role
            mockMvc.perform(get("/api/users").session(adminSession)
                            .param("role", "ADMIN"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].role", everyItem(is("ADMIN"))))
                    .andExpect(jsonPath("$.items[*].id", hasItem(u3)));

            // Filter by status INACTIVE
            mockMvc.perform(get("/api/users").session(adminSession)
                            .param("status", "INACTIVE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].isActive", everyItem(is(false))))
                    .andExpect(jsonPath("$.items[*].id", hasItem(u2)));

            // Filter by status ACTIVE
            mockMvc.perform(get("/api/users").session(adminSession)
                            .param("status", "ACTIVE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].isActive", everyItem(is(true))))
                    .andExpect(jsonPath("$.items[*].id", hasItem(u1)));

            // Pagination check: page 1 & page 2 return disjoint items + X-Total-Count
            MvcResult page1Res = mockMvc.perform(get("/api/users").session(adminSession)
                            .param("page", "1")
                            .param("size", "2"))
                    .andExpect(status().isOk())
                    .andExpect(header().exists("X-Total-Count"))
                    .andExpect(jsonPath("$.page").value(1))
                    .andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.items", hasSize(2)))
                    .andReturn();

            MvcResult page2Res = mockMvc.perform(get("/api/users").session(adminSession)
                            .param("page", "2")
                            .param("size", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page").value(2))
                    .andExpect(jsonPath("$.items", hasSize(2)))
                    .andReturn();

            List<Integer> p1Ids = JsonPath.read(page1Res.getResponse().getContentAsString(), "$.items[*].id");
            List<Integer> p2Ids = JsonPath.read(page2Res.getResponse().getContentAsString(), "$.items[*].id");
            for (Integer id : p1Ids) {
                assertFalse(p2Ids.contains(id), "Trang 1 và trang 2 không được trùng ID người dùng");
            }

            // Empty search result handled gracefully
            mockMvc.perform(get("/api/users").session(adminSession)
                            .param("search", "khong_ton_tai_xyz_99999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.items", hasSize(0)))
                    .andExpect(jsonPath("$.totalItems").value(0))
                    .andExpect(jsonPath("$.totalPages").value(1));

            // Invalid filter / pagination parameters
            mockMvc.perform(get("/api/users").session(adminSession).param("role", "SUPERADMIN"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(get("/api/users").session(adminSession).param("status", "UNKNOWN"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(get("/api/users").session(adminSession).param("page", "0"))
                    .andExpect(status().isBadRequest());
        } finally {
            cleanupUserById(u3);
            cleanupUserById(u2);
            cleanupUserById(u1);
        }
    }

    @Test
    @DisplayName("WP62-03: Chi tiết user trả thông tin an toàn, 404 khi không tồn tại, 400 ID lỗi và tuyệt đối không lộ trường bảo mật")
    void testUserDetailsAndSensitiveFieldProtection() throws Exception {
        int tempId = createTempUser("wp62_secret_check", "Nguoi Dung Kiem Tra", "STUDENT", true);
        String sentinelToken = "SECRET_RESET_TOKEN_HASH_VALUE_999";
        jdbcTemplate.update(
                "UPDATE users SET reset_token = ?, reset_token_expires_at = ? WHERE id = ?",
                sentinelToken, Timestamp.from(Instant.now().plusSeconds(900)), tempId
        );

        try {
            MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

            MvcResult listRes = mockMvc.perform(get("/api/users").session(adminSession)
                            .param("search", "wp62_secret_check"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].password").doesNotExist())
                    .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist())
                    .andExpect(jsonPath("$.items[0].resetToken").doesNotExist())
                    .andExpect(jsonPath("$.items[0].resetTokenHash").doesNotExist())
                    .andExpect(jsonPath("$.items[0].resetTokenExpiresAt").doesNotExist())
                    .andReturn();

            MvcResult detailRes = mockMvc.perform(get("/api/users/" + tempId).session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.user.id").value(tempId))
                    .andExpect(jsonPath("$.user.fullName").value("Nguoi Dung Kiem Tra"))
                    .andExpect(jsonPath("$.user.role").value("STUDENT"))
                    .andExpect(jsonPath("$.user.isActive").value(true))
                    .andExpect(jsonPath("$.user.createdAt").exists())
                    .andExpect(jsonPath("$.user.password").doesNotExist())
                    .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                    .andExpect(jsonPath("$.user.resetToken").doesNotExist())
                    .andExpect(jsonPath("$.user.resetTokenHash").doesNotExist())
                    .andExpect(jsonPath("$.user.resetTokenExpiresAt").doesNotExist())
                    .andReturn();

            String listBody = listRes.getResponse().getContentAsString();
            String detailBody = detailRes.getResponse().getContentAsString();
            for (String body : new String[]{listBody, detailBody}) {
                assertFalse(body.contains("MatKhauTest123"), "Không được lộ mật khẩu trong response");
                assertFalse(body.contains(sentinelToken), "Không được lộ reset token trong response");
                assertFalse(body.contains("resetToken"), "Không được lộ key resetToken");
                assertFalse(body.contains("passwordHash"), "Không được lộ key passwordHash");
            }

            // 404 nonexistent user
            mockMvc.perform(get("/api/users/999999").session(adminSession))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.success").value(false));

            // 400 invalid ID
            mockMvc.perform(get("/api/users/0").session(adminSession))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(get("/api/users/not-a-number").session(adminSession))
                    .andExpect(status().isBadRequest());
        } finally {
            cleanupUserById(tempId);
        }
    }

    @Test
    @DisplayName("WP62-04: Khóa và mở khóa tài khoản thành công, giữ nguyên role/mật khẩu, vô hiệu hóa đăng nhập & session")
    void testActivateDeactivateLifecycle() throws Exception {
        int tempId = createTempUser("wp62_toggle", "Hoc Vien Toggle", "STUDENT", true);
        String email = jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, tempId);
        String passwordBefore = jdbcTemplate.queryForObject("SELECT password FROM users WHERE id = ?", String.class, tempId);

        try {
            // Tài khoản đang hoạt động đăng nhập được bình thường
            MockHttpSession studentSession = CsrfTestSupport.loginWithCsrf(mockMvc, email, "MatKhauTest123");
            mockMvc.perform(get("/api/auth/me").session(studentSession)).andExpect(status().isOk());

            MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

            // Admin khóa tài khoản STUDENT
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/users/" + tempId + "/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.user.id").value(tempId))
                    .andExpect(jsonPath("$.user.isActive").value(false))
                    .andExpect(jsonPath("$.user.role").value("STUDENT"));

            Boolean activeInDb = jdbcTemplate.queryForObject("SELECT is_active FROM users WHERE id = ?", Boolean.class, tempId);
            String roleInDb = jdbcTemplate.queryForObject("SELECT role FROM users WHERE id = ?", String.class, tempId);
            String passwordAfterLock = jdbcTemplate.queryForObject("SELECT password FROM users WHERE id = ?", String.class, tempId);
            assertEquals(Boolean.FALSE, activeInDb);
            assertEquals("STUDENT", roleInDb);
            assertNotNull(passwordAfterLock);
            assertFalse(passwordAfterLock.isBlank());
            // Không xóa vật lý
            assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE id = ?", Integer.class, tempId));

            // Session đang mở bị từ chối khi kiểm tra /me & không thể đăng nhập mới
            mockMvc.perform(get("/api/auth/me").session(studentSession))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(CsrfTestSupport.withAnonCsrf(mockMvc, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"MatKhauTest123\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message", containsString("bị khóa")));

            // Admin mở khóa lại tài khoản
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/users/" + tempId + "/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.user.isActive").value(true));

            // Đăng nhập lại thành công
            MockHttpSession reactivatedSession = CsrfTestSupport.loginWithCsrf(mockMvc, email, "MatKhauTest123");
            mockMvc.perform(get("/api/auth/me").session(reactivatedSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(true));

            assertNotNull(passwordBefore);
        } finally {
            cleanupUserById(tempId);
        }
    }

    @Test
    @DisplayName("WP62-05: Chặn Admin tự khóa chính mình, chặn khóa Admin hoạt động cuối cùng và kiểm tra input/404/CSRF")
    void testSelfLockoutLastAdminGuardAndCsrfValidation() throws Exception {
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

        // 1. Admin (id = 1) không thể tự khóa mình (kể cả truyền header/query giả mạo)
        mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, adminSession, patch("/api/users/1/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false,\"userId\":999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        assertEquals(Boolean.TRUE, jdbcTemplate.queryForObject("SELECT is_active FROM users WHERE id = 1", Boolean.class));

        // 2. Bảo vệ nguyên tử Admin cuối cùng: trực tiếp ở DAO không thể khóa Admin duy nhất đang hoạt động
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE UPPER(role) = 'ADMIN' AND is_active = TRUE", Integer.class));
        assertEquals(0, userDAO.updateActiveStatus(1, false),
                "Không được phép khóa Quản trị viên hoạt động cuối cùng ở tầng DB");
        assertEquals(Boolean.TRUE, jdbcTemplate.queryForObject("SELECT is_active FROM users WHERE id = 1", Boolean.class));

        // 3. Kịch bản 2 Admin cùng khóa lẫn nhau đồng thời -> tối đa 1 người bị khóa, luôn giữ lại ít nhất 1 Admin hoạt động
        int admin2Id = createTempUser("wp62_concurrent_admin", "Concurrent Admin", "ADMIN", true);
        String admin2Email = jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, admin2Id);
        try {
            MockHttpSession admin2Session = CsrfTestSupport.loginWithCsrf(mockMvc, admin2Email, "MatKhauTest123");

            // Admin 2 vẫn không được tự khóa mình
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, admin2Session, patch("/api/users/" + admin2Id + "/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isBadRequest());

            // Admin 1 và Admin 2 đồng thời khóa lẫn nhau
            String csrfAdmin1 = CsrfTestSupport.fetchToken(mockMvc, adminSession);
            String csrfAdmin2 = CsrfTestSupport.fetchToken(mockMvc, admin2Session);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            try {
                Callable<Integer> lockAdmin2Task = () -> {
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return mockMvc.perform(patch("/api/users/" + admin2Id + "/status")
                                    .session(adminSession)
                                    .header(CsrfTestSupport.CSRF_HEADER, csrfAdmin1)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"isActive\":false}"))
                            .andReturn().getResponse().getStatus();
                };
                Callable<Integer> lockAdmin1Task = () -> {
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return mockMvc.perform(patch("/api/users/1/status")
                                    .session(admin2Session)
                                    .header(CsrfTestSupport.CSRF_HEADER, csrfAdmin2)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"isActive\":false}"))
                            .andReturn().getResponse().getStatus();
                };
                Future<Integer> f1 = pool.submit(lockAdmin2Task);
                Future<Integer> f2 = pool.submit(lockAdmin1Task);
                assertTrue(ready.await(5, TimeUnit.SECONDS));
                start.countDown();
                int s1 = f1.get(10, TimeUnit.SECONDS);
                int s2 = f2.get(10, TimeUnit.SECONDS);
                assertTrue((s1 == 200 || s1 == 409 || s1 == 403) && (s2 == 200 || s2 == 409 || s2 == 403),
                        "Status phải là 200/409/403 hợp lệ, thực tế: " + s1 + ", " + s2);
            } finally {
                pool.shutdownNow();
            }

            Integer remainingActiveAdmins = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE UPPER(role) = 'ADMIN' AND is_active = TRUE",
                    Integer.class
            );
            assertNotNull(remainingActiveAdmins);
            assertTrue(remainingActiveAdmins >= 1,
                    "Luôn phải còn ít nhất 1 Quản trị viên đang hoạt động sau thao tác đồng thời");

            // Khôi phục Admin #1 về TRUE nếu bị Admin #2 khóa trong race test trước khi cleanup Admin #2
            jdbcTemplate.update("UPDATE users SET is_active = TRUE WHERE id = 1");
            jdbcTemplate.update("UPDATE users SET is_active = TRUE WHERE id = ?", admin2Id);
            MockHttpSession freshAdminSession = CsrfTestSupport.loginWithCsrf(mockMvc, "admin@gmail.com", "123456");

            // 4. ID lỗi & 404 & payload lỗi
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, freshAdminSession, patch("/api/users/999999/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isNotFound());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, freshAdminSession, patch("/api/users/0/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, freshAdminSession, patch("/api/users/2/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, freshAdminSession, patch("/api/users/2/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":\"not-a-boolean\"}"))
                    .andExpect(status().isBadRequest());

            // 5. CSRF: thiếu token / sai token bị chặn 403 csrfError=true, token đúng -> 200
            mockMvc.perform(patch("/api/users/" + admin2Id + "/status")
                            .session(freshAdminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            mockMvc.perform(patch("/api/users/" + admin2Id + "/status")
                            .session(freshAdminSession)
                            .header(CsrfTestSupport.CSRF_HEADER, "wrong-csrf-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.csrfError").value(true));

            mockMvc.perform(CsrfTestSupport.withCsrf(mockMvc, freshAdminSession, patch("/api/users/" + admin2Id + "/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isActive\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.isActive").value(false));
        } finally {
            jdbcTemplate.update("UPDATE users SET is_active = TRUE WHERE id = 1");
            cleanupUserById(admin2Id);
        }
    }
}
