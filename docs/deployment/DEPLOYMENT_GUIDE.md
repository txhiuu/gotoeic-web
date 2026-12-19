# HƯỚNG DẪN TRIỂN KHAI, VẬN HÀNH & SAO LƯU HỆ THỐNG – GOTOEIC (WINDOWS 11)

Tài liệu áp dụng cho kiến trúc chính thức của **GoToeic**:
`React 18 + Vite 6 + Tailwind CSS` (build tĩnh vào `backend/src/main/resources/static/`) -> `REST API + HttpSession + CSRF` -> `Java 21 + Spring Boot 4.1.2 (JdbcTemplate)` -> `PostgreSQL 18`.

*(Mọi lệnh PowerShell dưới đây giả định bạn đang đứng tại thư mục gốc repository `gotoeic-web/`.)*

---

## 1. Yêu cầu Tiên quyết (Prerequisites)

| Thành phần | Phiên bản yêu cầu | Kiểm tra trên Windows PowerShell |
|---|---|---|
| **Java JDK** | Java 21 (LTS) | `java -version` |
| **Maven** | Sử dụng `backend\mvnw.cmd` có sẵn | `.\backend\mvnw.cmd -v` |
| **Node.js & npm** | **Node.js 24 LTS** (đã xác minh `v24.14.0` / `npm 11.21.0`; Vite `6.4.6` `engines`: `^18.0.0 || ^20.0.0 || >=22.0.0`, tránh dùng Node 18/20 EOL) | `node -v; npm -v` |
| **PostgreSQL** | PostgreSQL 18 (`psql`, `pg_dump`, `createdb`) | `psql --version` |
| **Trình duyệt kiểm thử** | Google Chrome, Microsoft Edge (bản mới nhất) | — |

---

## 2. Danh mục Biến Môi trường (Environment Variables)

Khởi tạo file cấu hình cục bộ từ mẫu (file thật bị Git ignore để tránh lộ cấu hình cá nhân):
```powershell
Copy-Item backend\src\main\resources\application.properties.example backend\src\main\resources\application.properties
```

Tham khảo [`.env.example`](../../.env.example). **Tuyệt đối không commit file `.env` hoặc ghi mật khẩu thật vào mã nguồn.**

| Biến môi trường | Bắt buộc | Mặc định an toàn | Ý nghĩa & Lưu ý bảo mật |
|---|---|---|---|
| `DB_URL` | Có (Prod/QA) | `jdbc:postgresql://localhost:5432/toeic_web_db` *(Dev fallback)* | Chuỗi kết nối PostgreSQL 18 — **Khi chạy QA bắt buộc đổi sang `toeic_web_qa`!** |
| `DB_USERNAME` | Có (Prod/QA) | `postgres` *(ví dụ local)* | Tài khoản DB; **khuyến nghị tạo user quyền tối thiểu** (`<QA_DATABASE_USER>` / `<APP_DB_USER>`) thay cho superuser `postgres` |
| `DB_PASSWORD` | **Bắt buộc** | *(Rỗng)* | Mật khẩu DB – truyền qua OS env var hoặc `application.properties` local, không hardcode |
| `APP_ENV` | Có | `dev` | Đặt `prod` khi triển khai production (chặn lộ `demoResetUrl`) |
| `APP_CORS_ALLOWED_ORIGINS` | Có | `http://localhost:*,http://127.0.0.1:*` | Origin được phép gửi Cookie Session (`allowCredentials=true`) |
| `APP_UPLOAD_DIR` | Tùy chọn | `uploads` | Thư mục lưu ghi âm Speaking, Media Upload và đệm Excel (`tmp-import/`) |
| `APP_MAX_UPLOAD_SIZE` | Tùy chọn | `15MB` | Giới hạn tệp upload Spring Multipart |
| `APP_MAX_REQUEST_SIZE` | Tùy chọn | `20MB` | Tổng dung lượng request Multipart |
| `AUTH_MAX_FAILED_ATTEMPTS` | Tùy chọn | `3` | Số lần đăng nhập sai trước khi khóa tạm |
| `AUTH_LOCK_DURATION_SECONDS` | Tùy chọn | `300` | Thời gian khóa tạm brute-force (`300s` = 5 phút, HTTP `429`) |
| `APP_AUTH_STRICT_EMAIL_CHECK` | Tùy chọn | `false` | Giữ `false` để chống dò tài khoản khi quên mật khẩu |
| `APP_AUTH_DEV_EXPOSE_RESET_LINK` | Có | `false` | Bắt buộc `false` ở môi trường Staging/Prod |
| `APP_AUTH_RESET_MAX_REQUESTS` | Tùy chọn | `5` | Số yêu cầu quên MK tối đa / 15 phút / email |
| `APP_AUTH_FRONTEND_BASE_URL` | Khi bật mail | *(Rỗng)* | URL Website tạo liên kết `/reset-password?token=...` (VD: `http://localhost:8080`) |
| `APP_MAIL_ENABLED` | Khi gửi thư thật | `false` | Đặt `true` để bật gửi email qua `JavaMailSender` |
| `MAIL_HOST` | Khi `APP_MAIL_ENABLED=true` | *(Rỗng)* | Ví dụ Gmail SMTP: `smtp.gmail.com` |
| `MAIL_PORT` | Khi bật mail | `587` | Cổng SMTP STARTTLS |
| `MAIL_USERNAME` | Khi bật mail | *(Rỗng)* | Tài khoản gửi SMTP |
| `MAIL_PASSWORD` | Khi bật mail | *(Rỗng)* | **App Password** Gmail 16 ký tự |
| `MAIL_FROM` | Khi bật mail | *(Rỗng)* | Địa chỉ From hiển thị trên email |
| `MAIL_SMTP_AUTH` | Tùy chọn | `true` | Bật xác thực SMTP |
| `MAIL_STARTTLS_ENABLE` | Tùy chọn | `true` | Bật STARTTLS |

> **Kiểm tra `.gitignore`:** `.gitignore` đã loại trừ `.env`, `.env.local`, `**/application-local.properties`, `backups/`, `uploads/`, `backend/uploads/`. File schema chuẩn [gotoeic.sql](../../database/schema/gotoeic.sql) và các file seed trong `database/seed/` **được theo dõi đầy đủ trên Git** để máy mới clone chạy lại được ngay.

### 2.1 Bảo mật Session Cookie & Transport (`Local` vs `QA` vs `Production`)

| Môi trường | Giao thức | Cấu hình Cookie hiện có / yêu cầu | Trạng thái trong Repo |
|---|---|---|---|
| **Local Development** | HTTP (`http://localhost:8080`) | `HttpOnly=true`, `SameSite=Lax`, `timeout=120m`, `Secure=false` (vì localhost không chạy TLS; nếu bật `Secure=true` trình duyệt sẽ không gửi `JSESSIONID` qua HTTP) | Đã cấu hình trong `application.properties.example` |
| **QA Testing (`toeic_web_qa`)** | HTTP localhost hoặc HTTPS nội bộ | Giữ `HttpOnly=true`, `SameSite=Lax`; chạy cùng origin `:8080` sau `npm run build` hoặc Vite proxy `:5173` | Phù hợp QA trên Windows 11 |
| **Production HTTPS** | **HTTPS bắt buộc (TLS)** | Cần cấu hình thêm `server.servlet.session.cookie.secure=true`, `server.forward-headers-strategy=framework` (nếu qua Reverse Proxy Nginx/Caddy) và đồng bộ `.secure(true)` khi logout | **`NOT IMPLEMENTED` / `NOT VERIFIED`** — Không triển khai Production khi chưa hoàn thiện TLS & cờ `Secure` |

---

## 3. Chuẩn bị & Phân tách Cơ sở dữ liệu PostgreSQL 18

> **NGUYÊN TẮC BẮT BUỘC:**
> - **`toeic_web_db`**: Database phát triển cá nhân (Dev). **Không** dùng cho kiểm thử ghi dữ liệu của QA Tester.
> - **`toeic_web_qa`**: Database dành riêng cho kiểm thử QA (Manual QA + Postman Smoke Test).

### 3.1 Thiết lập Database QA (`toeic_web_qa`) từ Backup hợp lệ *(Khuyến nghị cho QA Tester)*
1. Sao lưu **READ-ONLY** từ database đã có dữ liệu chuẩn được phê duyệt (`toeic_web_db` hoặc dùng bản dump sạch trong `backups/`):
   ```powershell
   $timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
   New-Item -ItemType Directory -Force -Path .\backups | Out-Null
   $env:PGPASSWORD = "<MAT_KHAU_POSTGRES>"
   pg_dump -h localhost -p 5432 -U postgres -d toeic_web_db -F p -f ".\backups\source_for_qa_$timestamp.sql"
   Remove-Item Env:PGPASSWORD
   ```
2. Tạo DB QA riêng và khôi phục dữ liệu sang **`toeic_web_qa`**:
   ```powershell
   createdb -h localhost -p 5432 -U postgres toeic_web_qa
   $env:PGCLIENTENCODING = "UTF8"
   psql -h localhost -p 5432 -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f ".\backups\source_for_qa_$timestamp.sql"
   ```
3. Kiểm tra **READ-ONLY** schema `16` bảng và `GOTOEIC_MOCK_TEST_01` trên `toeic_web_qa`:
   ```sql
   -- READ-ONLY VERIFICATION ONLY (ket noi toeic_web_qa)
   SELECT COUNT(*) AS table_count FROM information_schema.tables WHERE table_schema = 'public';
   SELECT id, exam_code, title, is_public FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01';
   ```
   **TUYỆT ĐỐI KHÔNG** chạy lại `gotoeic.sql`, `Data_TOEIC_Mau.sql`, `MockTest01_Full4Skills.sql` hay `scripts/wp3_remediate_postgres.sql` lên database đã có dữ liệu.

### 3.2 Trường hợp Khởi tạo DB Trống hoàn toàn mới (`toeic_web_db` hoặc `toeic_web_qa` rỗng)
1. Tạo CSDL trống mã hóa `UTF8` (thay tên DB đích phù hợp: `toeic_web_db` cho Dev hoặc `toeic_web_qa` cho QA):
   ```powershell
   createdb -h localhost -p 5432 -U postgres toeic_web_qa
   ```
2. Chạy lần lượt 3 file SQL (đúng thứ tự Schema -> Sample Dataset -> Mock Test 01 — **chỉ áp dụng cho DB trống mới tạo**):
   ```powershell
   $env:PGCLIENTENCODING = "UTF8"
   psql -h localhost -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f database\schema\gotoeic.sql
   psql -h localhost -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f database\seed\Data_TOEIC_Mau.sql
   psql -h localhost -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f database\seed\MockTest01_Full4Skills.sql
   ```
3. **Tạo / Cấp quyền Admin ban đầu (không dùng mật khẩu mặc định yếu ở môi trường thật):**
   - Sau khi khởi động Backend & Frontend trỏ vào DB đích, đăng ký tài khoản mới qua màn hình `/register` (mật khẩu tự động băm BCrypt và gán `STUDENT`).
   - Quản trị CSDL chạy câu lệnh nâng quyền trên đúng DB đó (**MUTATING SQL**):
   ```sql
   UPDATE users SET role = 'ADMIN', is_active = TRUE WHERE LOWER(email) = LOWER('<admin_email_da_dang_ky>');
   ```

### 3.3 Cảnh báo đối với Script SQL & PowerShell trong `scripts/`
- **`scripts/wp3_remediate_postgres.sql`**: Chứa các câu lệnh ghi dữ liệu lịch sử (`UPDATE` / `DELETE` trong `BEGIN/COMMIT`) được dùng **một lần** để khắc phục dữ liệu WP-3 cũ. **KHÔNG BAO GIỜ** chạy script này trong quy trình cài đặt mới hay kiểm thử QA; chỉ chạy khi có bản sao lưu đã kiểm chứng và phê duyệt trực tiếp từ Chủ dự án.
- **`scripts/run_wp3_postgres_migration.ps1` / `scripts/run_mock_test_01_postgres.ps1`**: Các runner quản trị có tham số chạy ghi dữ liệu (`-ApplyRemediation`, migration, seed). Thành viên mới / QA Tester không tự chạy các script ghi này khi chỉ cần verify/chạy ứng dụng.

---

## 4. Quy trình Build Frontend & Chạy Ứng dụng (Windows 11 PowerShell)

*(Mỗi khối lệnh dưới đây đều bắt đầu và kết thúc an toàn với đường dẫn thư mục rõ ràng để tránh chạy nhầm `backend\backend` hoặc `backend\frontend`.)*

### 4.1 Build React Frontend vào Spring Boot `static/` (Từ thư mục gốc `gotoeic-web/`)
```powershell
Set-Location frontend
npm ci
npm run build
Set-Location ..
```
Khi `backend/src/main/resources/static/index.html` đã được tạo, Spring Boot tại `http://localhost:8080` phục vụ đồng thời cả React UI lẫn REST API `/api/**` và `/media/mock01/` trên **cùng một origin**.

### 4.2 Terminal 1 – Khởi chạy Backend (Từ thư mục gốc `gotoeic-web/`)
> **Xác minh đúng Database QA:** Trước khi gọi `mvnw.cmd spring-boot:run`, kiểm tra lại `Write-Host $env:DB_URL` trong đúng cửa sổ PowerShell này phải là `toeic_web_qa` (nếu đang chạy QA), tuyệt đối không để fallback sang `toeic_web_db`.
```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_qa"   # Hoac toeic_web_db neu dang dev
$env:DB_USERNAME = "<QA_DATABASE_USER>"
$env:DB_PASSWORD = "<QA_DATABASE_PASSWORD>"
$env:APP_ENV = "dev"
$env:APP_AUTH_DEV_EXPOSE_RESET_LINK = "false"

Write-Host "Target DB_URL = $env:DB_URL"
Set-Location backend
.\mvnw.cmd spring-boot:run
```
Hoặc đóng gói thành JAR và chạy độc lập (từ thư mục gốc `gotoeic-web/`, vẫn giữ nguyên các `$env:*` ở trên trong cùng terminal):
```powershell
Set-Location backend
.\mvnw.cmd clean package -DskipTests
java -jar target\toeic-backend-0.0.1-SNAPSHOT.jar
```
Sau khi Backend khởi chạy, kiểm tra kết nối PostgreSQL bằng truy vấn READ-ONLY (trên `psql`):
```sql
SELECT datname, usename, application_name FROM pg_stat_activity WHERE datname IN ('toeic_web_db', 'toeic_web_qa') AND state IS NOT NULL;
```

### 4.3 Terminal 2 – Chạy Frontend chế độ Phát triển (Dev Mode tùy chọn)
Mở **một cửa sổ PowerShell mới tại thư mục gốc `gotoeic-web/`** (trong khi Terminal 1 vẫn chạy Backend tại `:8080`):
```powershell
Set-Location frontend
npm run dev
```
*(Vite dev server chạy ở `http://localhost:5173` và proxy `/api/**` sang `http://localhost:8080`.)*

---

## 5. Xác minh Sau khởi chạy (Post-Deployment Smoke Checks)

1. Mở trình duyệt tới `http://localhost:8080` -> Trang chủ hiển thị danh sách đề công khai, có `GoToeic – Mock Test 01`.
2. Kiểm tra API công khai: `GET http://localhost:8080/api/auth/csrf` -> HTTP `200`, có `csrfToken`.
3. Kiểm tra Swagger UI (môi trường dev/nội bộ): `http://localhost:8080/swagger-ui.html`.
4. Đăng nhập Admin -> mở `/admin` (biểu đồ Chart.js tải số liệu thực) và `/admin/import-export`.

---

## 6. Quy trình Sao lưu & Phục hồi (Backup & Recovery)

> **Cảnh báo:** Thao tác phục hồi (`psql -f`) đè lên CSDL sẽ thay đổi dữ liệu. Luôn chụp backup mới trước khi nâng cấp hoặc thực hiện thao tác ghi lớn.

### 6.1 Sao lưu Database PostgreSQL (READ-ONLY Dump)
Từ thư mục gốc repo:
```powershell
$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
New-Item -ItemType Directory -Force -Path .\backups | Out-Null
$env:PGPASSWORD = "<MAT_KHAU_POSTGRES>"
pg_dump -h localhost -p 5432 -U postgres -d toeic_web_db -F p -f ".\backups\gotoeic_backup_$timestamp.sql"
Remove-Item Env:PGPASSWORD
```
Kiểm tra tệp backup sau khi tạo: xác minh kích thước `> 0 bytes` và không có lỗi `$LASTEXITCODE -ne 0`.

### 6.2 Sao lưu Thư mục Media Uploads (`APP_UPLOAD_DIR`)
- Sao lưu định kỳ toàn bộ thư mục cấu hình tại `APP_UPLOAD_DIR` (mặc định `backend/uploads/`):
  - `speaking-recordings/` (gắn với `speaking_submissions`)
  - `toeic-media/images/` & `toeic-media/audio/` (gắn với `media_assets`)
- **Lưu ý khôi phục:** Đồng bộ thời điểm giữa backup SQL và bản sao lưu `uploads/` để không bị gãy liên kết tệp đĩa.

### 6.3 Quy trình Phục hồi An toàn (MUTATING — Chỉ chạy khi có sự cố)
1. Tắt Spring Boot Backend để tránh ghi đồng thời.
2. Tạo một DB mới kiểm chứng trước khi quyết định chuyển đổi DB chính:
```powershell
createdb -h localhost -U postgres toeic_web_restore_test
psql -h localhost -U postgres -d toeic_web_restore_test -v ON_ERROR_STOP=1 -f ".\backups\<ten_file_backup>.sql"
```

---

## 7. Quy trình Cập nhật An toàn (Safe Update Procedure)
*(Thực hiện từ thư mục gốc `gotoeic-web/`.)*

1. Sao lưu DB (`pg_dump`) + sao lưu thư mục `uploads/`.
2. Pull/cập nhật mã nguồn mới.
3. Build Frontend và test Backend tuần tự:
   ```powershell
   Set-Location frontend
   npm ci
   npm run build

   Set-Location ..\backend
   .\mvnw.cmd clean test
   Set-Location ..
   ```
4. Nếu bản cập nhật có SQL migration, **review trước**, chạy thử trên bản restore test (`toeic_web_restore_test` hoặc `toeic_web_qa`) trước khi áp dụng lên DB chính.
5. Khởi động lại Backend và thực hiện smoke test Login, Mock Test 01, History và `/admin`.

---

## 8. Xử lý Sự cố Thường gặp (Troubleshooting)

| Triệu chứng | Nguyên nhân | Cách khắc phục |
|---|---|---|
| Backend không khởi động (`FATAL: password authentication failed`) | Chưa đặt `$env:DB_PASSWORD` hoặc thiếu `application.properties` | Copy từ `.example` và kiểm tra `$env:DB_URL`, `$env:DB_USERNAME`, `$env:DB_PASSWORD` |
| API `POST`/`PUT`/`PATCH`/`DELETE` trả `HTTP 403 csrfError` | Thiếu header `X-CSRF-TOKEN` hoặc không gửi cookie `JSESSIONID` | Trong Postman chạy trước `0.1 Get CSRF Token` (`GET /api/auth/csrf`) |
| Đăng nhập đúng vẫn báo `HTTP 429` | Nhập sai 3 lần trước đó -> khóa tạm 5 phút | Chờ hết 5 phút hoặc kiểm tra bảng `login_attempts` |
| Trang con `/admin` hoặc `/exams/1` F5 báo 404 | Chưa build frontend hoặc chưa chạy qua Spring Boot `:8080` | Chạy `npm run build` rồi mở `http://localhost:8080` |
| Lỗi `503` khi Quên mật khẩu với `APP_MAIL_ENABLED=true` | Thiếu `MAIL_USERNAME`/`MAIL_PASSWORD` (App Password) hoặc tường lửa chặn port `587` | Kiểm tra biến SMTP hoặc đặt `APP_MAIL_ENABLED=false` ở môi trường nội bộ |
