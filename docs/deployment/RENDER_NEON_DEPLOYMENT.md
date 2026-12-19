# RENDER + NEON DEPLOYMENT GUIDE – GOTOEIC (WP-F)

Tài liệu hướng dẫn từng bước triển khai **GoToeic** lên **Render (Docker Web Service)** kết nối **Neon PostgreSQL** và **Cloudflare R2** phục vụ demo đồ án.

> **Lưu ý đồng bộ Git trước khi deploy:** Công cụ WP-F không tự động chạy `git add/commit/push`. Sau khi kiểm tra mọi thay đổi WP-F trong working tree, bạn cần tự **commit & push** lên nhánh GitHub (`main`) trước khi bấm **Manual Deploy** trên Render, nếu không Render sẽ build bản commit cũ (`da45ed0`).

---

## 1. Chuẩn bị trước khi lên Render

1. **Neon PostgreSQL:** Tạo project mới tại **Singapore (`ap-southeast-1`)** và nạp schema + dữ liệu sạch theo [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md). Lấy sẵn:
   - `DB_URL`: `jdbc:postgresql://<NEON_POOLER_HOST>/<DB_NAME>?sslmode=require`
   - `DB_USERNAME`: `<NEON_ROLE>`
   - `DB_PASSWORD`: `<NEON_PASSWORD>`
2. **Cloudflare R2:** Tạo bucket private + API token Read/Write theo [STORAGE_CONFIGURATION.md](STORAGE_CONFIGURATION.md). Lấy sẵn `R2_ENDPOINT`, `R2_BUCKET`, `R2_ACCESS_KEY`, `R2_SECRET_KEY`, `R2_REGION=auto`.
3. **GitHub Repository:** Đảm bảo các tệp WP-F (`Dockerfile`, `.dockerignore`, `render.yaml`, `application-prod.properties`, `HealthController.java`, `ProductionConfigValidator.java`, `MediaStorageService.java`, `R2S3Client.java`, ...) đã được bạn push lên nhánh triển khai.

---

## 2. Cấu hình Render Web Service (Docker)

Có thể sử dụng **Blueprint (`render.yaml`)** hoặc tạo thủ công **New → Web Service** kết nối GitHub repo `gotoeic-web`:

| Thiết lập Render | Giá trị khuyến nghị |
|---|---|
| **Environment / Runtime** | `Docker` |
| **Dockerfile Path** | `./Dockerfile` |
| **Region** | `Singapore` (gần Việt Nam & đồng bộ AWS Singapore của Neon) |
| **Branch** | `main` |
| **Plan** | `Free` (`512 MB RAM`, tự spin down sau `15` phút không truy cập) |
| **Health Check Path** | `/api/health` |
| **Auto-Deploy** | Tắt (`No`) hoặc bật sau khi bạn kiểm thử ổn định |

---

## 3. Nhập Environment Variables trên Render Dashboard

Vào **Service → Environment → Add Environment Variable**. **Tuyệt đối không gửi secret vào chat hay lưu vào `render.yaml`.**

### Nhóm bắt buộc
| Biến môi trường | Giá trị mẫu / Nguồn lấy |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `APP_ENV` | `prod` |
| `DB_URL` | `jdbc:postgresql://<NEON_POOLER_HOST>/<DB_NAME>?sslmode=require` *(bắt buộc dùng host `-pooler` và `sslmode=require`)* |
| `DB_USERNAME` | `<NEON_ROLE_NAME>` |
| `DB_PASSWORD` | `<NEON_PASSWORD>` |
| `SESSION_COOKIE_SECURE` | `true` |
| `SESSION_COOKIE_SAMESITE` | `lax` |
| `APP_AUTH_DEV_EXPOSE_RESET_LINK` | `false` |
| `APP_AUTH_FRONTEND_BASE_URL` | `https://<TEN_SERVICE_CUA_BAN>.onrender.com` *(cập nhật ngay sau khi Render cấp domain)* |
| `BOOTSTRAP_ADMIN_EMAIL` | Email Admin khởi tạo lần đầu *(tùy chọn sau khi đã tạo xong)* |
| `BOOTSTRAP_ADMIN_PASSWORD` | Mật khẩu mạnh cho Admin lần đầu (≥ 8 ký tự, chữ + số/ký tự đặc biệt, băm BCrypt; không lưu vào SQL/Git) |
| `BOOTSTRAP_ADMIN_NAME` | `GoToeic Administrator` |
| `STORAGE_PROVIDER` | `r2` |
| `R2_ENDPOINT` | `https://<ACCOUNT_ID>.r2.cloudflarestorage.com` |
| `R2_BUCKET` | `<R2_BUCKET_NAME>` |
| `R2_ACCESS_KEY` | `<R2_ACCESS_KEY>` |
| `R2_SECRET_KEY` | `<R2_SECRET_KEY>` |
| `R2_REGION` | `auto` |

### Nhóm tùy chọn / an toàn
| Biến môi trường | Giá trị | Ghi chú |
|---|---|---|
| `APP_CORS_ALLOWED_ORIGINS` | *(Để trống)* | React chạy cùng origin trên Render; chỉ điền domain HTTPS cụ thể nếu thật sự cần. |
| `APP_MAIL_ENABLED` | `false` | Render Free có thể chặn cổng SMTP `25/465/587`. |
| `SWAGGER_ENABLED` | `false` | Tắt Swagger UI công khai trên production. |
| `DB_POOL_MAX` | `5` | Phù hợp Neon Free & Render 512MB. |
| `DB_POOL_MIN_IDLE` | `0` | Cho phép Neon autosuspend khi không có traffic. |

---

## 4. Quy trình Build & Kiểm tra Log Deploy

1. Nhấn **Manual Deploy → Deploy latest commit**.
2. Quan sát tab **Logs** của Render:
   - **Stage 1 (`frontend-build`):** `npm ci` + `vite build` đóng gói static SPA + `297` media vào `backend/src/main/resources/static`.
   - **Stage 2 (`backend-build`):** `mvn -B package -DskipTests` tạo `/app/app.jar`.
   - **Stage 3 (`runtime`):** Khởi chạy non-root Java 21 với `-XX:MaxRAMPercentage=70.0 -XX:MaxMetaspaceSize=128m`.
   - Kiểm tra log ứng dụng khởi động thành công:
     - `[WP-F STORAGE] Active runtime upload storage provider: r2`
     - `Tomcat started on port ...`
     - Không có `IllegalStateException` từ `ProductionConfigValidator` hay `Unable to acquire JDBC Connection`.
3. Khi Render báo **Live** và `/api/health` trả `200`, kiểm tra đăng nhập tài khoản Admin đã được bootstrap từ `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` (hoặc tạo theo [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md)) và chạy bảng kiểm thử [DEPLOYMENT_SMOKE_TEST.md](DEPLOYMENT_SMOKE_TEST.md).

---

## 5. Giới hạn Gói Miễn phí (Free-Tier Disclaimers)

- **Render Free:** `512 MB RAM`, spin down sau `15` phút không có truy cập → lần mở đầu tiên mất ~`40–60` giây (cold start); filesystem tạm thời; session `HttpSession` trong RAM mất khi service restart/spin down; cổng SMTP có thể bị chặn.
- **Neon Free:** Compute scale-to-zero khi idle (`minimum-idle=0` + `connection-timeout=30000` đã cấu hình để chịu cold wake), giới hạn dung lượng lưu trữ & compute CU-hours hàng tháng.
- **Cloudflare R2 Free:** Trong hạn mức lưu trữ và Class A/B operations miễn phí.
- **Không dùng cron ping giữ sống giả tạo:** Hệ thống không thiết lập cron pinging để đánh lừa cơ chế autosuspend của Render/Neon. Môi trường này phục vụ **demo công khai / nghiệm thu đồ án**, chưa cấu hình cho thi trực tuyến quy mô lớn có SLA.
