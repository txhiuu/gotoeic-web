package com.nhom5.toeicbackend.config;

import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.time.Clock;
import java.util.Arrays;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}")
    private String[] allowedOriginPatterns;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> csrfProtectionFilter() {
        OncePerRequestFilter filter = new OncePerRequestFilter() {
            @Override
            protected boolean shouldNotFilter(HttpServletRequest request) {
                String uri = request.getRequestURI();
                String contextPath = request.getContextPath();
                String path = (contextPath != null && !contextPath.isEmpty() && uri != null && uri.startsWith(contextPath))
                        ? uri.substring(contextPath.length())
                        : (uri != null ? uri : "");
                return !(path.equals("/api") || path.startsWith("/api/"));
            }

            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                    throws ServletException, IOException {
                try {
                    if (!CsrfInterceptor.validateRequest(request, response)) {
                        return;
                    }
                } catch (Exception ex) {
                    throw new ServletException("Không thể xác thực CSRF token", ex);
                }
                filterChain.doFilter(request, response);
            }
        };
        FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        return registration;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = allowedOriginPatterns == null
                ? new String[0]
                : Arrays.stream(allowedOriginPatterns)
                        .map(s -> s == null ? "" : s.trim())
                        .filter(s -> !s.isEmpty())
                        .toArray(String[]::new);
        if (origins.length == 0) {
            return;
        }
        registry.addMapping("/api/**")
                .allowedOriginPatterns(origins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type", "Authorization", "Accept", "X-Requested-With", AuthSessionHelper.CSRF_HEADER_NAME)
                .exposedHeaders("X-Total-Count")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Bảo vệ các API quản trị và thao tác Thêm / Sửa / Xóa dữ liệu (CSRF đã kiểm tra ở tầng Filter trước DispatcherServlet)
        registry.addInterceptor(new AdminInterceptor(sessionAuthService))
                .addPathPatterns(
                        "/api/questions", "/api/questions/**",
                        "/api/exams", "/api/exams/**",
                        "/api/users", "/api/users/**",
                        "/api/admin", "/api/admin/**"
                )
                .order(1);
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/admin.html", "/admin");
        for (String route : new String[]{
                "/login", "/register", "/forgot-password", "/reset-password",
                "/exams/*", "/result", "/history", "/profile", "/progress", "/leaderboard",
                "/admin", "/admin/login", "/admin/questions", "/admin/exams",
                "/admin/speaking-writing", "/admin/categories", "/admin/users",
                "/admin/stimuli", "/admin/media", "/admin/stimuli-media", "/admin/import-export"
        }) {
            registry.addViewController(route).setViewName("forward:/index.html");
        }
    }
}
