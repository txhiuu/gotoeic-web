# WP-F – PRE-DEPLOYMENT READINESS AUDIT (GOTOEIC: RENDER + NEON + CLOUDFLARE R2)

**Ngày kiểm tra:** `2026-12-19`  
**Repository:** `D:\BTL_WebJava\KTra1\gotoeic-web`  
**Trạng thái Git trước WP-F:** Branch `main` (`da45ed0` – working tree clean)  
**Kiến trúc triển khai mục tiêu:** React SPA (đóng gói trong `backend/src/main/resources/static/`) → Java 21 / Spring Boot 4.1.2 (Render Docker Web Service + TLS Proxy) → Neon PostgreSQL (Pooled SSL) + Cloudflare R2 (Runtime Uploads).

---

## 1. Hiện trạng kỹ thuật qua Audit trực tiếp mã nguồn

### 1.1. Backend (`backend/`)
- **Runtime & Dependencies (`backend/pom.xml`):** Java 21, Spring Boot `4.1.2`, `spring-boot-starter-data-jdbc` (`JdbcTemplate`), `spring-boot-starter-webmvc`, `spring-boot-starter-mail`, `spring-security-crypto` (`BCryptPasswordEncoder`), `poi-ooxml 5.3.0`, `springdoc-openapi-starter-webmvc-ui 3.2.0`, `postgresql` (`runtime`), `h2` (`test`). Không có JWT hay JPA/Hibernate.
- **Database config (`backend/src/main/resources/application.properties`):**
  - Đọc `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}` nhưng đang đặt fallback local `${DB_URL:jdbc:postgresql://localhost:5432/toeic_web_db}` và `${DB_USERNAME:postgres}`.
  - HikariCP đang đặt `maximum-pool-size=10`, `minimum-idle=5`, `connection-timeout=20000`, chưa tối ưu `minimum-idle`/`idle-timeout` cho Neon scale-to-zero Free tier.
  - Chưa có file `application-prod.properties` tách biệt.
- **Port & Reverse Proxy:**
  - Chưa cấu hình `server.port=${PORT:8080}` (Render cấp port động qua biến `PORT`).
  - Chưa cấu hình `server.forward-headers-strategy` -> `request.isSecure()` và `request.getScheme()` trong `AuthController.resolveSafeBaseUrl()` sẽ trả `http` sau TLS Reverse Proxy của Render nếu không xử lý `X-Forwarded-Proto`.
- **Session Cookie & CSRF:**
  - `application.properties` đã có `server.servlet.session.cookie.http-only=true`, `same-site=lax`, `timeout=120m`.
  - Chưa có `server.servlet.session.cookie.secure=true` cho môi trường HTTPS production.
  - `AuthController.logout()` (dòng 126–131) tạo `ResponseCookie.from("JSESSIONID", "")` với `httpOnly(true)` và `sameSite("Lax")`, nhưng chưa đặt `.secure(request.isSecure())`.
  - `CsrfProtectionFilter` (`WebConfig`) + `CsrfInterceptor` dùng Synchronizer Token (`HttpSession` + header `X-CSRF-TOKEN`, `MessageDigest.isEqual`) hoạt động bình thường qua HTTPS khi session cookie đi kèm.
- **CORS (`WebConfig.java`):** Lấy từ `app.cors.allowed-origins` (`http://localhost:*,http://127.0.0.1:*` mặc định). Khi frontend và backend phục vụ cùng origin trên Render, có thể giới hạn `APP_CORS_ALLOWED_ORIGINS` về đúng domain Render HTTPS (`https://<app>.onrender.com`).
- **Health check & OpenAPI:**
  - Hiện chưa có endpoint `/api/health`.
  - `OpenApiConfig.java` đang hardcode `.servers(List.of(new Server().url("http://localhost:8080")...))`.
- **SMTP (`PasswordResetDeliveryService.java`):**
  - Hỗ trợ fail-fast nếu `app.env=prod` và `app.mail.enabled=true` nhưng thiếu SMTP credentials; không lộ token vào log.
  - Tuy nhiên Render Free chặn/giới hạn outbound SMTP port (`25/465/587`), nên cần để `APP_MAIL_ENABLED=false` mặc định trên bản demo miễn phí nếu chưa dùng relay/paid plan.

### 1.2. Frontend (`frontend/`)
- **Stack (`frontend/package.json`):** React `18.3.1`, Vite `6.0.5`, Tailwind CSS `3.4.17`, React Router `6.28.0`, Chart.js `4.6.3`. Có `frontend/package-lock.json`.
- **Build & Static Integration (`frontend/vite.config.js`):** Build trực tiếp ra `../backend/src/main/resources/static` (`emptyOutDir: true`).
- **Same-origin API & Bảo mật (`frontend/src/api/client.js`, `index.js`):**
  - `API_BASE = ''`, mọi fetch đều dùng relative path `/api/...` với `credentials: 'include'` và header `X-CSRF-TOKEN`.
  - Tìm kiếm toàn bộ `frontend/src/` xác nhận **0** URL `localhost`, `http://` hay `127.0.0.1` trong mã nguồn React, và `historyApi.getByUserId` đã bỏ qua `userId` client truyền lên.
- **SPA Routing (`App.jsx` & `WebConfig.java`):** Đầy đủ `ViewController` forward các route React Router (`/login`, `/exams/*`, `/history`, `/profile`, `/progress`, `/leaderboard`, `/admin/*`, ...) về `/index.html`.

### 1.3. Phân loại Tài nguyên & Lưu trữ (Storage Audit)

| Nhóm | Nội dung cụ thể | Hiện trạng lưu trữ | Mức độ bền vững trên Render Free | Giải pháp WP-F |
|---|---|---|---|---|
| **Loại 1 – Static Assets** | `297` tệp đề thi chuẩn (`mock01`=73, `mock02`=73, `mock03`=73, `mock04`=73, `toeic`=5 SVG) | `frontend/public/media/**` → Vite copy vào `backend/src/main/resources/static/media/**` → đóng gói vào JAR | **Bền vững** (nằm trong container image / classpath) | Giữ nguyên đóng gói trong Docker JAR; đảm bảo `.dockerignore` không loại trừ `media/`. |
| **Loại 2 – Runtime Uploads** | • File ghi âm Speaking học viên (`POST /api/exam/speaking/upload-recording`)<br>• Ảnh/Audio Admin upload (`POST /api/admin/media/upload`, `/{id}/replace`, `DELETE /{id}`) | Ghi ra local filesystem `${app.upload.dir:uploads}/speaking-recordings/` và `toeic-media/{images,audio}/`; stream qua `MediaController` (`/api/media/recordings/{fileName}`, `/api/media/files/{fileName}`) | **KHÔNG BỀN VỮNG** (Render Free dùng ephemeral filesystem — mọi file bị mất sau restart/redeploy/spin down) | Xây dựng `MediaStorageService` adapter hỗ trợ **Cloudflare R2 S3-compatible** (`STORAGE_PROVIDER=r2`) qua Java 21 `HttpClient` + AWS SigV4; giữ nguyên URL `/api/media/...` & kiểm tra quyền sở hữu ở `MediaController`. |
| **Tệp tạm ngắn hạn** | Staging Excel Import (`AdminExcelImportService` lưu tạm vào `${uploadDir}/tmp-import/` giữa `validate` và `confirm`, rồi xóa ngay) | Local temp + cache memory (`StagedImportBatch`) | Phù hợp tác vụ ngắn hạn (nếu container sleep giữa bước Preview và Confirm cần upload lại Excel) | Giữ nguyên phạm vi ngắn hạn trong `tmp-import/`. |

### 1.4. Database Audit (`database/`)
- **Schema (`database/schema/gotoeic.sql`):** Idempotent, tạo đủ `16` bảng (`users`, `exams`, `exam_sections`, `parts`, `topics`, `levels`, `media_assets`, `stimuli`, `questions`, `exams_questions`, `exam_results`, `user_exam_details`, `login_attempts`, `speaking_submissions`, `writing_submissions`, `exam_drafts`), đủ PK, FK, unique constraints (`uq_exam_results_submission`, ...), index và `ON CONFLICT DO NOTHING`.
- **Seed dữ liệu (`database/seed/`):**
  - `Data_TOEIC_Mau.sql` (`parts`, `topics`, `levels`, `56` câu mẫu tham chiếu `/media/toeic/*.svg`).
  - `MockTest01_Full4Skills.sql`, `MockTest01_Split_LR_SW.sql`, `MockTest02_LR_SW.sql`, `MockTest03_LR.sql`, `MockTest03_SW.sql`, `MockTest04_LR_SW.sql` — tất cả tham chiếu đường dẫn tương đối `/media/...`.
- **Rủi ro bảo mật nghiêm trọng đã phát hiện và khắc phục trước deploy:**
  - Phiên bản trước đây của `gotoeic.sql` có chèn sẵn tài khoản mẫu với mật khẩu mặc định dạng plaintext (rủi ro **CRITICAL** khi đưa lên Internet). Đã loại bỏ hoàn toàn câu lệnh seed tài khoản/mật khẩu khỏi `database/schema/gotoeic.sql` và thay bằng cơ chế khởi tạo Admin qua biến môi trường (`BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`) được băm `BCrypt` qua `PasswordEncoder` trong `AdminBootstrapInitializer`.

### 1.5. Môi trường Docker cục bộ
- Đã kiểm tra `docker --version`: `Docker version 29.0.1, build eedd969` có cài đặt trên Windows.
- Đã kiểm tra `docker info`: trả lỗi `open //./pipe/dockerDesktopLinuxEngine: The system cannot find the file specified` → **Docker Desktop daemon hiện chưa được khởi động** trên máy.

---

## 2. Tổng hợp điểm sẵn sàng & Các hạng mục cần thực hiện ở WP-F

### Đã sẵn sàng
- [x] Kiến trúc monolith hợp nhất React SPA + Spring Boot cùng origin (không cần host frontend rời).
- [x] Bảo mật Session + CSRF + BCrypt + brute-force `429` + IDOR protection (`WP-B`, `WP-C`, `WP-D`, `WP-E`, `WP-E2`).
- [x] Không có `localhost`/`IP LAN` trong bundle Frontend (`API_BASE = ''`).
- [x] `297` media tĩnh Mock 01–04 nằm trong `frontend/public/media/`.
- [x] Schema SQL 16 bảng & toàn bộ seed SQL đã có tính idempotent.

### Cần hoàn thiện ngay trong mã nguồn (Phase 2–4)
1. **Tạo `application-prod.properties`** (`SPRING_PROFILES_ACTIVE=prod`): bắt buộc lấy `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` từ biến môi trường (không fallback `localhost`), tối ưu HikariCP cho Neon Free (`maximum-pool-size=5`, `minimum-idle=0`, `idle-timeout=300000`, `max-lifetime=600000`), tắt chi tiết lỗi (`server.error.include-stacktrace=never`, `include-message=never`, `include-binding-errors=never`, `include-exception=false`), bật `server.port=${PORT:8080}`, `server.forward-headers-strategy=native`, `server.servlet.session.cookie.secure=${SESSION_COOKIE_SECURE:true}`.
2. **Hardening `AuthController.logout()` & `OpenApiConfig`:** Đồng bộ `.secure(request.isSecure())` cho `ResponseCookie` khi logout; sửa `OpenApiConfig` không hardcode `http://localhost:8080` khi ở server thật.
3. **Bổ sung `GET /api/health` (`HealthController`):** Trả `200 OK` JSON tối giản, **không query PostgreSQL**, tránh đánh thức Neon scale-to-zero.
4. **Storage Abstraction + Cloudflare R2 S3-Compatible (`MediaStorageService`):** Dùng Java 21 `HttpClient` + AWS SigV4 (không cần thêm thư viện nặng giúp giữ dung lượng JAR và RAM thấp cho Render 512MB), hỗ trợ `STORAGE_PROVIDER=local|r2`, stream có hỗ trợ `Range` trong `MediaController`, fail-fast nếu `STORAGE_PROVIDER=r2` thiếu `R2_*`, và giữ 100% kiểm tra session/ownership trước khi đọc R2.
5. **Tạo `Dockerfile`, `.dockerignore`, `render.yaml`, `.env.production.example`:** Multi-stage Docker build (Node 24 build Vite → Maven build JAR → Eclipse Temurin Java 21 JRE Alpine chạy non-root với giới hạn `-XX:MaxRAMPercentage=75.0` / `PORT`).

### Các Blocker cần người dùng thao tác thủ công (Phase 5–7)
1. Tạo **Neon PostgreSQL project** mới (ưu tiên region Singapore/AWS gần Render), chạy script khởi tạo `gotoeic.sql` + seed sạch, và cấu hình biến môi trường `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` (mật khẩu mạnh, được băm BCrypt tự động khi khởi chạy lần đầu) trên Render.
2. Tạo **Cloudflare R2 bucket** + cặp API Access Key / Secret Key (S3 API token).
3. Khởi động **Docker Desktop** nếu muốn build/test Docker image cục bộ trên Windows.
4. Push code đã nghiệm thu lên GitHub và tạo **Render Web Service (Docker, Singapore)** + nhập toàn bộ secret env vars trên Render Dashboard để cấp URL live và chạy Live Smoke Test (`DEP-01..DEP-18`).
