# PRODUCTION CONFIGURATION – GOTOEIC (WP-F)

Tài liệu mô tả cấu hình chuẩn hóa cho môi trường production tại [application-prod.properties](../../backend/src/main/resources/application-prod.properties).

---

## 1. Profile Activation & Fail-Fast Guards

- **Profile:** Kích hoạt bằng biến môi trường `SPRING_PROFILES_ACTIVE=prod` (cũng được đặt mặc định trong `Dockerfile` và `render.yaml`).
- **Tách biệt file cấu hình cục bộ:** `.dockerignore` loại trừ `**/application.properties` và `.env*` để không vô tình đóng gói thông tin localhost/mật khẩu dev vào Docker image.
- **Bảo vệ fail-fast tại khởi động (`ProductionConfigValidator.java`):**
  1. Bắt buộc có `DB_URL` (hoặc `SPRING_DATASOURCE_URL`), `DB_USERNAME`, `DB_PASSWORD` — **không fallback về `localhost:5432`**.
  2. Chặn khởi động nếu `DB_URL` trỏ `localhost`, `127.0.0.1` hoặc có `sslmode=disable`.
  3. Bắt buộc `APP_ENV=prod` và `APP_AUTH_DEV_EXPOSE_RESET_LINK=false`.
  4. Chặn wildcard `*` trong `APP_CORS_ALLOWED_ORIGINS`.
  5. Nếu `APP_MAIL_ENABLED=true`, `PasswordResetDeliveryService` cũng fail-fast nếu thiếu cấu hình SMTP.

---

## 2. Database Pool cho Neon PostgreSQL (Free Tier)

| Thuộc tính | Giá trị Production | Lý do kỹ thuật |
|---|---|---|
| `spring.datasource.url` | `${DB_URL:${SPRING_DATASOURCE_URL}}` | Dùng Neon **pooled** JDBC endpoint (`-pooler...neon.tech/...?sslmode=require`). |
| `maximum-pool-size` | `5` (`DB_POOL_MAX`) | Giới hạn kết nối phù hợp Render Free 1 instance & Neon Free. |
| `minimum-idle` | `0` (`DB_POOL_MIN_IDLE`) | Cho phép pool giải phóng hết kết nối khi idle để Neon scale-to-zero tự động ngủ. |
| `idle-timeout` | `300000` (`5` phút) | Giải phóng connection nhàn rỗi trước chu kỳ autosuspend. |
| `max-lifetime` | `600000` (`10` phút) | Làm mới connection trước khi PgBouncer/Neon đóng kết nối cũ. |
| `connection-timeout` | `30000` (`30` giây) | Chịu được thời gian cold wake ~1–5 giây của Neon sau khi autosuspend. |

---

## 3. Session, CSRF & HTTPS Reverse Proxy (Render TLS)

- **Port động:** `server.port=${PORT:8080}` đọc đúng biến `PORT` do Render cấp lúc runtime.
- **Reverse Proxy:** `server.forward-headers-strategy=native` và `server.tomcat.use-relative-redirects=true` giúp Tomcat nhận diện đúng header `X-Forwarded-Proto: https` từ Render Edge Proxy -> `request.isSecure()` trả `true`, liên kết reset mật khẩu tạo dạng `https://...`.
- **Session Cookie:**
  - `server.servlet.session.cookie.http-only=true`
  - `server.servlet.session.cookie.secure=${SESSION_COOKIE_SECURE:true}`
  - `server.servlet.session.cookie.same-site=${SESSION_COOKIE_SAMESITE:lax}`
  - `server.servlet.session.timeout=120m`
  - `AuthController.logout()` set `.secure(request.isSecure())` khi xóa cookie `JSESSIONID` (`Max-Age=0`).
- **CSRF Token:** `CsrfProtectionFilter` (`WebConfig`) & `CsrfInterceptor` xác thực header `X-CSRF-TOKEN` bằng `MessageDigest.isEqual` trên mọi `POST/PUT/PATCH/DELETE` tới `/api/**`. Frontend sử dụng `API_BASE = ''` cùng origin nên cookie `SameSite=Lax; Secure` và header CSRF hoạt động đồng bộ qua HTTPS.
- **Giới hạn RAM Render Free:** Session lưu trong RAM JVM của 1 instance → sẽ bị xóa khi service spin down hoặc redeploy (hành vi bình thường của Render Free demo, không cấu hình Redis giả lập HA).

---

## 4. Error Hardening, CORS & OpenAPI

- `server.error.include-stacktrace=never`, `include-message=never`, `include-binding-errors=never`, `include-exception=false`, `spring.h2.console.enabled=false`.
- CORS: Khi `APP_CORS_ALLOWED_ORIGINS` để trống (mặc định trong `prod`), `WebConfig.addCorsMappings()` không mở cross-origin nào vì React SPA chạy cùng origin với Backend.
- `SWAGGER_ENABLED=false` tắt `/swagger-ui.html` và `/v3/api-docs` trên môi trường public demo; `OpenApiConfig` dùng `url("/")` thay cho `http://localhost:8080`.
- `GET /api/health` (`HealthController`) trả `200 OK` JSON tối giản (`{"status":"UP","service":"gotoeic-backend"}`), **không truy vấn PostgreSQL** để không đánh thức Neon liên tục.
