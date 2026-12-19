# WP-F REPORT – PRODUCTION READINESS & DEPLOYMENT (RENDER + NEON + CLOUDFLARE R2)

**Dự án:** GoToeic – Website ôn luyện & thi thử TOEIC 4 kỹ năng  
**Giai đoạn:** WP-F – Production Readiness & Deployment  
**Trạng thái triển khai (`Deployment status`):** **`PREPARED_WAITING_FOR_MANUAL_DEPLOY`**  
**Điểm dừng:** Đã hoàn thiện toàn bộ cấu hình production, storage R2 adapter, Dockerfile, bộ test & tài liệu deployment; dừng chờ chủ dự án thao tác cấp tài nguyên Neon/R2/GitHub/Render trước khi chuyển sang **WP-G**.

---

## 1. Overview

### Mục tiêu
Chuẩn hóa toàn bộ backend Spring Boot, frontend React SPA, cơ sở dữ liệu PostgreSQL, cơ chế lưu trữ file tải lên và cấu hình Docker/Render để triển khai GoToeic lên **Render Web Service (Docker)** kết nối **Neon PostgreSQL (SSL)** và **Cloudflare R2 (S3-compatible)** ở quy mô demo đồ án.

### Kiến trúc sau Deployment
```text
Browser (HTTPS / Same-Origin)
   │  GET /, /media/*, /api/health, /api/*
   │  HttpSession Cookie (HttpOnly, Secure, SameSite=Lax) + X-CSRF-TOKEN
   ▼
Render Edge TLS Reverse Proxy (X-Forwarded-Proto: https)
   │
   ▼
Docker Container (eclipse-temurin:21-jre-alpine, non-root appuser, PORT)
   └── Spring Boot 4.1.2 Monolith (Java 21 + JdbcTemplate)
         ├── Static React 18 SPA + 297 Media đề thi (/static/**)
         ├── Health Check: GET /api/health (không chạm DB)
         ├── REST APIs (SessionAuth, CSRF, RBAC, Admin, Exams, SW)
         ├── HikariCP (min=0, max=5) ──(SSL Pooled)──▶ Neon PostgreSQL (16 bảng)
         └── MediaStorageService ───────(AWS SigV4)──▶ Cloudflare R2 Private Bucket
```

---

## 2. Source Changes

### File tạo mới
| File | Vai trò & Lý do |
|---|---|
| [application-prod.properties](../../backend/src/main/resources/application-prod.properties) | Profile production cô lập (`SPRING_PROFILES_ACTIVE=prod`): đọc DB từ env vars không fallback `localhost`, pool Neon tối ưu autosuspend, `server.port=${PORT:8080}`, `forward-headers-strategy=native`, cookie `Secure`, tắt stacktrace/SQL/H2/Swagger mặc định, bật `STORAGE_PROVIDER=r2` và cấu hình `app.bootstrap.admin.*` (mặc định rỗng). |
| [HealthController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/HealthController.java) | Cung cấp `GET /api/health` công khai trả `200 OK` JSON tối giản (`{"status":"UP","service":"gotoeic-backend"}`), không truy vấn DB để tránh đánh thức Neon Free scale-to-zero. |
| [ProductionConfigValidator.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/ProductionConfigValidator.java) | Guard `@Profile("prod")` fail-fast lúc khởi động nếu thiếu `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`, DB trỏ `localhost`/`127.0.0.1`, có `sslmode=disable`, `app.env != prod`, bật `dev-expose-reset-link`, hoặc mở wildcard CORS `*`. |
| [MediaStorageService.java](../../backend/src/main/java/com/nhom5/toeicbackend/service/MediaStorageService.java) | Lớp trừu tượng lưu trữ runtime uploads (`local` cho dev/test, `r2` cho Render production), chặn path traversal object key và fail-fast nếu `STORAGE_PROVIDER=r2` thiếu thông số R2 HTTPS. |
| [R2S3Client.java](../../backend/src/main/java/com/nhom5/toeicbackend/service/R2S3Client.java) | Client S3-compatible gọn nhẹ bằng Java 21 `HttpClient` + AWS SigV4 (`PutObject`, `GetObject`, `DeleteObject`), không thêm AWS SDK cồng kềnh vào Render Free 512MB RAM. |
| [WpFProductionReadinessTest.java](../../backend/src/test/java/com/nhom5/toeicbackend/WpFProductionReadinessTest.java) | Bộ `5` JUnit test kiểm tra `/api/health`, `Secure` logout cookie, fail-fast của `ProductionConfigValidator`, giao thức SigV4/R2 trên `HttpServer` thực tế và contract của `application-prod.properties`. |
| [PasswordEncoderConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/PasswordEncoderConfig.java) | Khai báo bean `PasswordEncoder` (`BCryptPasswordEncoder`) tách riêng khỏi `WebConfig` để tránh circular dependency với `SessionAuthService`. |
| [AdminBootstrapInitializer.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/AdminBootstrapInitializer.java) | `ApplicationRunner` khởi tạo tài khoản `ADMIN` an toàn từ biến môi trường (`BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`, `BOOTSTRAP_ADMIN_NAME`) với kiểm tra độ mạnh, băm `BCrypt`, chỉ tạo khi chưa tồn tại và không ghi mật khẩu/hash ra log. |
| [WpFAdminBootstrapTest.java](../../backend/src/test/java/com/nhom5/toeicbackend/WpFAdminBootstrapTest.java) | Bộ `3` JUnit test (`ADM-BOOT-01..03`) kiểm chứng bootstrap Admin bằng `BCrypt`, không lộ secret trong log, không ghi đè user hiện hữu, từ chối cấu hình yếu/thiếu và kiểm tra tĩnh `gotoeic.sql`. |
| [Dockerfile](../../Dockerfile) | Multi-stage Docker build: Stage 1 `node:24-alpine` (`npm ci` + `npm run build`), Stage 2 `maven:3.9-eclipse-temurin-21-alpine` đóng gói `app.jar`, Stage 3 `eclipse-temurin:21-jre-alpine` chạy non-root `appuser` với `-XX:MaxRAMPercentage=70.0 -XX:MaxMetaspaceSize=128m`. |
| [.dockerignore](../../.dockerignore) | Loại bỏ `.git`, `.env*`, `backups/`, `uploads/`, `**/application.properties`, `node_modules/`, `target/` khỏi image nhưng giữ nguyên `frontend/public/media/**`. |
| [render.yaml](../../render.yaml) | Blueprint cấu hình Render Web Service (`docker`, `singapore`, `free`, `healthCheckPath: /api/health`, `autoDeploy: false`, đầy đủ env vars không chứa secret, bao gồm `BOOTSTRAP_ADMIN_*`). |
| `docs/deployment/*` (`10` tệp) | Hoàn thiện `WP_F_PRE_DEPLOY_AUDIT.md`, `.env.production.example`, `PRODUCTION_CONFIGURATION.md`, `STORAGE_CONFIGURATION.md`, `DATABASE_MIGRATION_GUIDE.md`, `RENDER_NEON_DEPLOYMENT.md`, `DEPLOYMENT_SMOKE_TEST.md`, `ROLLBACK_AND_BACKUP.md`, `WP_F_ADMIN_REMEDIATION.md`, `WP_F_REPORT.md`. |

### File chỉnh sửa
| File | Thay đổi & Lý do |
|---|---|
| [AuthController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java) | Bổ sung `.secure(request.isSecure())` khi xóa cookie `JSESSIONID` ở `/api/auth/logout` để khớp thuộc tính `Secure` trên HTTPS Render mà vẫn tương thích HTTP local. |
| [WebConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java) | Bỏ qua đăng ký CORS mapping nếu `app.cors.allowed-origins` rỗng trong `prod` (chế độ same-origin thuần, không mở wildcard). |
| [OpenApiConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/OpenApiConfig.java) | Đổi server URL từ `http://localhost:8080` sang relative `/` để đặc tả API không trỏ về localhost. |
| [MediaController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/MediaController.java) | Ủy quyền đọc stream `/api/media/recordings/{fileName}` & `/api/media/files/{fileName}` qua `MediaStorageService`, giữ nguyên toàn bộ kiểm tra session active + ownership trước khi trả file. |
| [SpeakingWritingController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/SpeakingWritingController.java) | Ủy quyền ghi bản ghi Speaking qua `MediaStorageService` + dọn object nếu lỗi DB, giữ nguyên object key `speaking-recordings/...` & kiểm tra quyền hiện hành. |
| [AdminMediaController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AdminMediaController.java) | Ủy quyền upload/replace/delete tệp media Admin qua `MediaStorageService`, giữ nguyên kiểm tra magic bytes, MIME & reference check. |
| [application.properties.example](../../backend/src/main/resources/application.properties.example) | Bổ sung đồng bộ `server.port=${PORT:8080}`, `app.storage.provider=${STORAGE_PROVIDER:local}` và cấu hình `app.bootstrap.admin.*` (giữ nguyên `application.properties` local của dev không ghi đè). |
| [UserDAOImpl.java](../../backend/src/main/java/com/nhom5/toeicbackend/dao/UserDAOImpl.java) | Tiêm `PasswordEncoder` dùng chung (tương thích `new BCryptPasswordEncoder()` mặc định) để băm và xác thực mật khẩu nhất quán giữa luồng auth thường và bootstrap Admin. |
| [gotoeic.sql](../../database/schema/gotoeic.sql) | Loại bỏ toàn bộ `INSERT INTO users` chứa tài khoản mẫu và mật khẩu plaintext yếu khỏi schema PostgreSQL production. |
| [README.md](../../README.md) | Cập nhật Mục 8 sang hướng dẫn khởi tạo `ADMIN` qua `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` và `STUDENT` tự đăng ký qua `/register`. |

---

## 3. Production Security Verification

- **Session & Cookie:** `HttpOnly=true`, `Secure=true` qua Render HTTPS (`SESSION_COOKIE_SECURE`), `SameSite=Lax`, timeout `120m`; logout xóa session + cookie đồng bộ flag `Secure`. Session lưu trong RAM 1 instance (mất khi restart/spin down theo đặc tính Render Free).
- **HTTPS Reverse Proxy:** `server.forward-headers-strategy=native` + `use-relative-redirects=true` giúp Tomcat nhận đúng `X-Forwarded-Proto: https`, tránh tạo link HTTP hoặc redirect sai giao thức.
- **CSRF Protection:** `CsrfProtectionFilter` kiểm tra `X-CSRF-TOKEN` từ `HttpSession` bằng `MessageDigest.isEqual` trên mọi `POST/PUT/PATCH/DELETE` tới `/api/**`.
- **Secrets & Env Handling:** Không có password, DB URL thật, SMTP password hay R2 secret nào trong Git, `.env.production.example`, `render.yaml` hay Docker image (`.dockerignore` loại `.env*` & `application.properties`).
- **Database Security:** Bắt buộc Neon pooled SSL (`sslmode=require`), chặn `localhost`/no-SSL tại startup; loại bỏ hoàn toàn tài khoản và mật khẩu mặc định khỏi `gotoeic.sql`, thay bằng `AdminBootstrapInitializer` tạo `ADMIN` an toàn từ biến môi trường (`BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`) và băm `BCrypt` qua `PasswordEncoder` (chi tiết tại [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md) và [WP_F_ADMIN_REMEDIATION.md](WP_F_ADMIN_REMEDIATION.md)).
- **File Storage Security:** Bucket Cloudflare R2 đặt private hoàn toàn; `MediaController` xác thực người dùng hoạt động (`SessionAuthService`) và quyền sở hữu (`userId` hoặc `ADMIN`) trước khi proxy stream tệp ghi âm.

---

## 4. Build and Tests

### Frontend (`frontend/`)
- `npm ci`: Thành công (`added 137 packages`, Exit `0`).
- `npm run build`: Thành công (`vite v6.4.6`, `✓ 1626 modules transformed`, `✓ built in 6.46s`, Exit `0`).
- Quét bundle `backend/src/main/resources/static/` (`*.js`, `*.css`, `*.html`): **`BUNDLE_URL_HITS=0`** (không chứa `localhost`, `127.0.0.1`, hay IP LAN `192.168.*`); **`STATIC_MEDIA_FILES=297`**.

### Backend JUnit (`backend/`)
- Lệnh: `.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"` (H2 PostgreSQL Mode)
- Kết quả sau chỉnh sửa cuối cùng: **`Tests run: 139, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS` trong `53.569 s`)**:
  - `AdminCrudTest`: `3/3`, `BackendTest`: `10/10`, `DangNhapTest`: `3/3`, `ExamResultControllerTest`: `5/5`, `LoginTest`: `2/2`, `LuongNghiepVuTest`: `3/3`, `MockTest01Full4SkillsTest`: `5/5`, `MockTest03And04ExpansionTest`: `4/4`, `MockTestExpansionSplitTest`: `2/2`, `NopBaiApiTest`: `3/3`, `NopBaiTest`: `2/2`, `SpaRoutingTest`: `2/2`, `SwaggerDocTest`: `1/1`, `ToeicBackendApplicationTests`: `4/4`, `Wp2SecurityAndExamTest`: `9/9`, `Wp3DatabaseAndDatasetTest`: `6/6`, `Wp4AccountProfileTest`: `6/6`, `Wp4aCsrfSecurityTest`: `6/6`, `Wp4bSmtpIntegrationTest`: `5/5`, `Wp61AdminDashboardAuthTest`: `5/5`, `Wp62UserManagementTest`: `5/5`, `Wp63QuestionBankManagementTest`: `4/4`, `Wp64ExamManagementTest`: `3/3`, `Wp7AnalyticsImportExportTest`: `8/8`, `WpBSecureSubmissionTest`: `5/5`, `WpCSessionAndIdorTest`: `5/5`, `WpDTypedDtoAndLearnerProtectionTest`: `4/4`, `WpE2StudentStatsLeaderboardTest`: `8/8`, `WpESecureQuestionScopeTest`: `3/3`, **`WpFAdminBootstrapTest`: `3/3`**, **`WpFProductionReadinessTest`: `5/5`**.
- Kiểm tra đóng gói JAR (`.\mvnw.cmd -B package -o -DskipTests ...`): `BUILD SUCCESS`, tạo `target/toeic-backend-0.0.1-SNAPSHOT.jar` (`153,085,233 bytes`), xác nhận chứa `BOOT-INF/classes/application-prod.properties`, `BOOT-INF/classes/static/index.html`, và `297` tệp dưới `BOOT-INF/classes/static/media/`.

### Docker & Live Smoke Tests
- **Docker:** `docker --version` = `Docker version 29.0.1, build eedd969`. Khi kiểm tra `docker info`, daemon trả lỗi `open //./pipe/dockerDesktopLinuxEngine: The system cannot find the file specified` (**Docker Desktop chưa được khởi động** trên máy Windows). Do đó chưa chạy `docker build` / `docker run` trực tiếp trong phiên này.
- **Smoke Tests (`DEP-01..DEP-18`):** **`18/18 BLOCKED`** (chưa có Render live URL, Neon DB và Cloudflare R2 credentials). Chi tiết tại [DEPLOYMENT_SMOKE_TEST.md](DEPLOYMENT_SMOKE_TEST.md).

---

## 5. Deployment Status

**`PREPARED_WAITING_FOR_MANUAL_DEPLOY`**

### Các bước thủ công người dùng cần thực hiện để lên môi trường Live
1. *(Tùy chọn trên Windows)* Mở **Docker Desktop** nếu muốn tự test build & run image cục bộ:
   `docker build -t gotoeic-web:local .`
2. Tạo **Neon PostgreSQL Project** (AWS Singapore), chạy `gotoeic.sql` + bộ seed chuẩn theo [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md).
3. Tạo **Cloudflare R2 Private Bucket** + **API Token (Object Read & Write)** theo [STORAGE_CONFIGURATION.md](STORAGE_CONFIGURATION.md).
4. Kiểm tra kỹ diff, sau đó tự thực hiện **`git add` / `git commit` / `git push`** lên GitHub (nhánh `main`).
5. Tạo/chạy **Render Web Service** (Docker, Singapore, `/api/health`), nhập đầy đủ Environment Variables trực tiếp trên Render Dashboard (không ghi vào file/chat) theo [RENDER_NEON_DEPLOYMENT.md](RENDER_NEON_DEPLOYMENT.md) và bấm **Deploy**.
6. Sau khi Render **Live**, kiểm tra đăng nhập tài khoản Admin khởi tạo qua `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` (chi tiết tại [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md)), bật công khai các đề mong muốn tại `/admin/exams` và thực hiện kiểm tra `DEP-01..DEP-18`.

---

## 6. Free-Tier Limitations

- **Render Free:** `512 MB RAM`, spin down sau `15` phút không có inbound traffic, cold start `~40–60` giây, filesystem tạm thời (sẽ mất tệp ghi âm nếu không bật R2), cổng outbound SMTP có thể bị chặn (`APP_MAIL_ENABLED=false`), `HttpSession` trong RAM mất khi restart/spin down.
- **Neon Free:** Giới hạn storage và compute CU-hours hàng tháng, compute tự ngủ (`scale-to-zero`) khi idle (đã cấu hình Hikari `minimum-idle=0`, `connection-timeout=30000` và `/api/health` không chạm DB).
- **Cloudflare R2 Free:** Giới hạn storage & số lượt gọi API miễn phí theo tháng.
- **Khẳng định phạm vi:** Không cấu hình cron ping để lách giới hạn ngủ của Render/Neon; hạ tầng miễn phí này chỉ phù hợp **demo công khai / bảo vệ đồ án**, chưa phù hợp thi đồng thời quy mô lớn có cam kết SLA.

---

## 7. Remaining Issues & Acceptance Checklist (Section M)

### Vấn đề chưa hoàn tất (cần thao tác ngoài môi trường local)
1. Docker Desktop daemon chưa chạy trên máy dev → `docker build` chưa được kiểm chứng trực tiếp bằng engine.
2. Neon database, Cloudflare R2 bucket và Render Web Service chưa được khởi tạo → chưa có kết nối thực tế và chưa có URL công khai.
3. Thay đổi WP-F hiện chưa được commit/push lên GitHub (tuân thủ quy tắc không tự ý `git add/commit/push`).

### Đối chiếu Điều kiện Nghiệm thu Section M (Cập nhật trung thực)
- [x] Production profile (`application-prod.properties`) hoàn thiện và có test fail-fast.
- [x] Không dùng local database fallback trong production (`ProductionConfigValidator`).
- [x] Frontend (`npm ci` + `npm run build` trong WP-F trước đó) và Backend (`mvnw clean test`, `139/139 PASS`) thành công; không chứa `localhost` trong JS/HTML/CSS bundle đã build.
- [ ] Docker image build thành công *(đã tạo `Dockerfile` & `.dockerignore`; chờ khởi động Docker Desktop hoặc build trên Render)*.
- [ ] Database Neon được cấu hình và kết nối thực tế *(chờ người dùng tạo project & nạp schema/seed)*.
- [x] Hướng dẫn chuẩn bị dữ liệu demo sạch và bảo mật tài khoản Admin đã sẵn sàng ([DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md)).
- [x] Session / CSRF / HTTPS proxy headers đã cấu hình và phủ JUnit (`WpFProductionReadinessTest`) *(chờ xác nhận qua HTTPS Render thật)*.
- [x] Adapter Cloud Storage R2 hoàn thành, phủ JUnit S3 SigV4 (`R2S3Client`) *(chờ nhập credentials R2 bucket thật trên Render)*.
- [x] Health check `GET /api/health` an toàn, không chạm DB và trả HTTP `200`.
- [ ] Website có URL truy cập Internet và chạy `DEP-01..DEP-18` *(chờ manual deploy lên Render)*.
- [x] Tài liệu deployment, rollback, smoke test và `WP_F_REPORT.md` đầy đủ.

---

## 8. WP-G Handoff Checklist

Sau khi triển khai thành công lên Render + Neon + R2, chuyển sang **WP-G – Final Regression & Acceptance** với các đầu việc ưu tiên:
1. Thực thi toàn bộ bảng `DEP-01..DEP-18` trên URL Render thật và ghi nhận kết quả thực tế vào [DEPLOYMENT_SMOKE_TEST.md](DEPLOYMENT_SMOKE_TEST.md).
2. Xác nhận cookie `JSESSIONID` mang đủ `HttpOnly; Secure; SameSite=Lax` qua HTTPS và luồng refresh F5 các route React Router không lỗi `404`.
3. Xác nhận tài khoản Admin sử dụng mật khẩu mạnh riêng (khởi tạo qua `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`, không còn tài khoản/mật khẩu mặc định trong SQL/DB), các đề Mock Test 01–04 được kiểm định hiển thị/âm thanh/ảnh và upload Speaking qua Cloudflare R2 vẫn phát lại được sau khi restart Render Web Service.
4. Chạy đối chiếu bảo mật cuối cùng (`Student` vs `ADMIN` RBAC, IDOR History/Recordings, anti-leak `correctAnswer`, thống kê `/api/stats/me` & `/api/leaderboard` với dữ liệu thật trên Neon).
