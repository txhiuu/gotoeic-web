package com.nhom5.toeicbackend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Tai lieu dac ta API (Swagger / OpenAPI 3).
 * Swagger UI : http://localhost:8080/swagger-ui.html
 * JSON spec  : http://localhost:8080/v3/api-docs
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI goToeicOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("GoToeic API")
                        .version("2.0.0")
                        .description("API Website ôn luyện & thi thử TOEIC 4 kỹ năng (GoToeic): Auth/HttpSession/CSRF, Mock Test 01, Practice, Speaking/Writing, Admin Management, Analytics & Excel Import/Export."))
                .servers(List.of(new Server().url("http://localhost:8080").description("Local / Windows 11")));
    }
}
