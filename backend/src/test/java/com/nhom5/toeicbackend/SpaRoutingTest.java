package com.nhom5.toeicbackend;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SpaRoutingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("React SPA bundle tồn tại trong static/ và tải được ở /index.html")
    void testReactBundleServed() throws Exception {
        assertTrue(new ClassPathResource("static/index.html").exists(), "static/index.html phải tồn tại");

        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<div id=\"root\"></div>")));
    }

    @Test
    @DisplayName("Các route React Router forward về /index.html và /admin.html redirect về /admin")
    void testSpaRouteForwarding() throws Exception {
        for (String route : new String[]{
                "/login", "/register", "/forgot-password", "/reset-password",
                "/exams/1", "/result", "/history", "/profile", "/progress", "/leaderboard",
                "/admin", "/admin/login", "/admin/questions", "/admin/exams",
                "/admin/users", "/admin/categories", "/admin/stimuli", "/admin/media", "/admin/import-export"
        }) {
            mockMvc.perform(get(route))
                    .andExpect(status().isOk())
                    .andExpect(forwardedUrl("/index.html"));
        }

        mockMvc.perform(get("/admin.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
    }
}
