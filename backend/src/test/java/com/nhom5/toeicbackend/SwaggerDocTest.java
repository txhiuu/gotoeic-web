package com.nhom5.toeicbackend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Đảm bảo tài liệu Swagger sinh ra đúng và đồng bộ đầy đủ các API từ WP-1 đến WP-7. */
@SpringBootTest
@AutoConfigureMockMvc
class SwaggerDocTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Swagger: /v3/api-docs trả về đặc tả OpenAPI 3 đầy đủ các API Auth, Exam, Student, Admin & WP-7")
    void testApiDocs() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("GoToeic API"))
                .andExpect(jsonPath("$.paths['/api/auth/csrf']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/profile']").exists())
                .andExpect(jsonPath("$.paths['/api/exams']").exists())
                .andExpect(jsonPath("$.paths['/api/exam/submit']").exists())
                .andExpect(jsonPath("$.paths['/api/practice/start']").exists())
                .andExpect(jsonPath("$.paths['/api/questions']").exists())
                .andExpect(jsonPath("$.paths['/api/history']").exists())
                .andExpect(jsonPath("$.paths['/api/users']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/exams']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/analytics/summary']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/import-export/template']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/export/questions']").exists())
                .andReturn();

        if ("true".equalsIgnoreCase(System.getProperty("syncOpenApiDocs"))) {
            ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
            Object tree = mapper.readValue(result.getResponse().getContentAsString(StandardCharsets.UTF_8), Object.class);
            Path target = Paths.get("..", "docs", "api", "openapi.json").toAbsolutePath().normalize();
            Files.createDirectories(target.getParent());
            Files.writeString(target, mapper.writeValueAsString(tree) + "\n", StandardCharsets.UTF_8);
        }
    }
}
