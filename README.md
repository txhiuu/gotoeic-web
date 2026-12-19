# GoToeic – Website Ôn Luyện & Thi Thử TOEIC 4 Kỹ Năng

## 1. Giới thiệu GoToeic

**GoToeic** là ứng dụng Web ôn luyện và thi thử TOEIC trực tuyến dành cho **Học viên (`STUDENT`)** và **Quản trị viên (`ADMIN`)**, xây dựng theo kiến trúc **Client–Server**:

```text
React 18 + Vite 6 + Tailwind CSS 3 + React Router 6 (API Client + In-memory CSRF)
                         │
                         │ REST API (/api/**) + HttpSession (JSESSIONID HttpOnly) + X-CSRF-TOKEN
                         ▼
Java 21 + Spring Boot 4.1.2 (WebMVC + JdbcTemplate + BCrypt + JavaMail + Apache POI)
                         │
                         ▼
                   PostgreSQL 18
```

### Tính năng chính

- **Khách & Học viên (`STUDENT`)**
  - Màn hình giới thiệu thương hiệu GoToeic (`~3 giây`, hiển thị một lần mỗi phiên trình duyệt, hỗ trợ nút `Bỏ qua`, phím `Escape` và `prefers-reduced-motion`).
  - Luyện thử nhanh ngay tại trang chủ và ôn luyện theo **4 kỹ năng TOEIC** (`Listening`, `Reading`, `Speaking`, `Writing`) tách theo từng Part (`Part 1–7`, `Speaking Tasks 1–11`, `Writing Tasks 1–8`).
  - Làm đề thi thử độc lập theo nhóm kỹ năng **Listening & Reading (200 câu · 120 phút)** và **Speaking & Writing (19 nhiệm vụ · 80 phút)**, hoặc thi từng phần tách biệt (`Listening 45p`, `Reading 75p`, `Speaking ~20p`, `Writing ~60p`), hỗ trợ bấm giờ, đánh dấu câu hỏi, phát audio, ghi âm Speaking (`MediaRecorder`) và lưu nháp Writing.
  - Bảo mật đáp án: không trả `correctAnswer` cho Guest/Student trước khi nộp bài; chấm điểm tự động MCQ và quy đổi thang điểm TOEIC, hiển thị lời giải chi tiết, transcript và rubric sau khi nộp.
  - Quản lý tài khoản: Đăng ký, Đăng nhập (chống brute-force 3 lần sai khóa 5 phút / HTTP `429`), Hồ sơ cá nhân, Đổi mật khẩu, Quên & Đặt lại mật khẩu, Lịch sử làm bài và Tổng hợp tiến độ cá nhân.
- **Quản trị viên (`ADMIN`)**
  - Phân quyền RBAC ở Backend (`AdminInterceptor`) kèm bảo vệ CSRF Synchronizer Token (`X-CSRF-TOKEN`) trên toàn bộ API ghi dữ liệu.
  - Dashboard phân tích số liệu trực tiếp từ PostgreSQL bằng Chart.js (`Người dùng`, `Đề thi`, `Câu hỏi theo kỹ năng/Part`, `Xu hướng làm bài`, `Phổ điểm`) và xuất báo cáo Excel/CSV.
  - Quản lý Người dùng (tìm kiếm, lọc, khóa/mở khóa tài khoản).
  - Quản lý Ngân hàng Câu hỏi 4 kỹ năng, Danh mục (`Part`, `Topic`, `Level`), `Stimulus` và tải lên `Media Asset` (bảo vệ khóa đề chuẩn `GOTOEIC_MOCK_TEST_01` và các tệp media `/media/mock0*`).
  - Biên soạn Đề thi, cấu hình `Section` và bật/tắt trạng thái công khai (`is_public`).
  - Import ngân hàng câu hỏi từ file Excel (`.xlsx`, có bước kiểm tra hợp lệ trước khi ghi DB) và Export dữ liệu Excel/CSV.

---

## 2. Công nghệ Sử dụng

- **Backend (`backend/`):**
  - Java `21`, Spring Boot `4.1.2` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jdbc`)
  - Database access bằng `JdbcTemplate` kết hợp PostgreSQL JDBC driver (`org.postgresql:postgresql`, không dùng JPA/Hibernate)
  - Xác thực & Bảo mật: `HttpSession` (`JSESSIONID`), `BCryptPasswordEncoder`, CSRF Synchronizer Token (`X-CSRF-TOKEN`)
  - Tiện ích: `spring-boot-starter-mail` (`JavaMailSender`), Apache POI (`poi-ooxml 5.3.0`), SpringDoc OpenAPI (`3.2.0`)
- **Frontend (`frontend/`):**
  - React `^18.3.1`, React DOM `^18.3.1`, React Router DOM `^6.28.0`, Vite `^6.0.5`
  - Styling & Biểu đồ: Tailwind CSS `^3.4.17`, Lucide React `^0.469.0`, `chart.js ^4.6.3`, `react-chartjs-2 ^6.0.0`
- **Cơ sở dữ liệu:**
  - PostgreSQL `18` (môi trường cục bộ / QA)
  - H2 In-Memory `MODE=PostgreSQL` (môi trường kiểm thử tự động JUnit)

---

## 3. Cấu trúc Thư mục

```text
gotoeic-web/
├── .env.example                                   # Biến môi trường mẫu (tham khảo, không chứa mật khẩu thật)
├── .gitignore
├── README.md
├── backend/                                       # Ứng dụng Spring Boot (Java 21 + Maven Wrapper)
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
│       ├── main/
│       │   ├── java/com/nhom5/toeicbackend/       # Config, Controller, Service, DAO, Model, Util
│       │   └── resources/
│       │       ├── application.properties         # Đọc biến môi trường hệ điều hành (DB, Session, CORS, SMTP)
│       │       └── static/                        # Sản phẩm build từ frontend (HTML/JS/CSS + media/)
│       └── test/
│           ├── java/com/nhom5/toeicbackend/       # Bộ JUnit 5 + MockMvc tests trên H2
│           └── resources/                         # application.properties, schema.sql, data.sql dùng cho test
├── database/
│   ├── schema/
│   │   └── gotoeic.sql                            # Schema 16 bảng PostgreSQL 18 + seed nền (idempotent)
│   └── seed/
│       ├── Data_TOEIC_Mau.sql                     # Dữ liệu mẫu WP-3 (parts, topics, levels, câu hỏi nền)
│       ├── MockTest01_Full4Skills.sql             # Đề gốc Mock Test 01 (219 câu, 42 stimuli, 73 media)
│       ├── MockTest01_Split_LR_SW.sql             # Tách Mock Test 01 -> _LR (200 câu) & _SW (19 câu), ẩn bản gốc
│       └── MockTest02_LR_SW.sql                   # Bộ Mock Test 02 LR & SW (219 câu, 42 stimuli, 73 media)
├── frontend/                                      # Ứng dụng ReactJS + Vite + Tailwind CSS
│   ├── index.html
│   ├── package.json
│   ├── tailwind.config.js
│   ├── vite.config.js                             # Proxy /api -> :8080, build outDir -> backend static/
│   ├── public/media/
│   │   ├── mock01/{audio,images}/                 # 60 MP3 + 13 JPG thực của Mock Test 01
│   │   └── mock02/{audio,images}/                 # 60 MP3 + 13 JPG thực của Mock Test 02
│   └── src/                                       # API client, contexts, layouts, components, pages
├── scripts/                                       # Script migration & verify an toàn cho PostgreSQL 18
│   ├── run_wp3_postgres_migration.ps1
│   ├── run_mock_test_01_postgres.ps1
│   ├── run_mock_expansion_qa_postgres.ps1         # Nạp Split Mock 01 + Mock 02 an toàn trên toeic_web_qa
│   └── mock_test_expansion_qa_verify.sql          # 25 kiểm tra READ-ONLY sau khi nạp mở rộng đề thi
└── docs/
    ├── api/                                       # openapi.json & GoToeic.postman_collection.json
    ├── deployment/                                # DEPLOYMENT_GUIDE.md & RELEASE_CHECKLIST.md
    ├── qa/                                        # Kế hoạch, kịch bản & bằng chứng kiểm thử QA
    └── reports/                                   # Hồ sơ rà soát và báo cáo các gói công việc
```

---

## 4. Yêu cầu Môi trường (Windows 11)

- **Java JDK 21** (ví dụ Eclipse Temurin hoặc Oracle JDK 21) và đã cấu hình biến `JAVA_HOME`.
- **Maven Wrapper** đi kèm sẵn tại `backend/mvnw.cmd` (Apache Maven `3.10.0`, không bắt buộc cài Maven rời).
- **Node.js** tương thích Vite 6 (`^18.0.0 || ^20.0.0 || >=22.0.0` LTS) và `npm`.
- **PostgreSQL 18** (`psql.exe`, `pg_dump.exe` trong `PATH` hoặc thư mục `C:\Program Files\PostgreSQL\18\bin`) khi chạy trực tiếp với database thật.
- Trình duyệt hiện đại: Google Chrome hoặc Microsoft Edge.

---

## 5. Cơ chế `.env` & Biến môi trường

> **Lưu ý quan trọng:** Backend Spring Boot **không** tích hợp thư viện tự động nạp file `.env`. File [`.env.example`](.env.example) chỉ là danh sách tham khảo tên biến; khi chạy Backend trên Windows 11, bạn cần thiết lập biến môi trường trực tiếp trong **PowerShell hiện tại** (`$env:...`) hoặc trong **Windows Environment Variables** (User/System). Không lưu hoặc commit mật khẩu thật lên Git.

| Biến môi trường | Mặc định trong `application.properties` | Mô tả |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/toeic_web_db` | Chuỗi JDBC kết nối PostgreSQL (`toeic_web_db` cho Dev, `toeic_web_qa` cho QA) |
| `DB_USERNAME` | `postgres` | Tài khoản PostgreSQL |
| `DB_PASSWORD` | *(rỗng)* | Mật khẩu PostgreSQL (bắt buộc thiết lập qua env var khi chạy thật) |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:*,http://127.0.0.1:*` | Origin được phép gửi request kèm Cookie (`JSESSIONID` + `X-CSRF-TOKEN`) |
| `AUTH_MAX_FAILED_ATTEMPTS` | `3` | Số lần đăng nhập sai liên tiếp trước khi tạm khóa |
| `AUTH_LOCK_DURATION_SECONDS` | `300` | Thời gian tạm khóa đăng nhập (300 giây = 5 phút, trả HTTP `429`) |
| `APP_ENV` | `dev` | Môi trường chạy (`dev` / `prod`) |
| `APP_AUTH_STRICT_EMAIL_CHECK` | `false` | Kiểm tra email chặt trong luồng quên mật khẩu |
| `APP_AUTH_DEV_EXPOSE_RESET_LINK` | `false` | Chỉ bật `true` ở dev cục bộ nếu chưa cấu hình SMTP |
| `APP_AUTH_RESET_MAX_REQUESTS` | `5` | Giới hạn lượt yêu cầu đặt lại mật khẩu mỗi 15 phút |
| `APP_AUTH_FRONTEND_BASE_URL` | *(rỗng)* | URL gốc Frontend để tạo liên kết đặt lại mật khẩu (ví dụ `http://localhost:8080`) |
| `APP_MAIL_ENABLED` | `false` | Bật/tắt gửi email qua SMTP |
| `MAIL_HOST` / `MAIL_PORT` | *(rỗng)* / `587` | Máy chủ và cổng SMTP (ví dụ `smtp.gmail.com`) |
| `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | *(rỗng)* | Thông tin xác thực SMTP và địa chỉ gửi thư |
| `MAIL_SMTP_AUTH` / `MAIL_STARTTLS_ENABLE` | `true` / `true` | Bật xác thực SMTP và STARTTLS |
| `APP_UPLOAD_DIR` | `uploads` | Thư mục lưu file media và bản ghi âm Speaking tải lên |
| `APP_MAX_UPLOAD_SIZE` / `APP_MAX_REQUEST_SIZE` | `15MB` / `20MB` | Giới hạn kích thước tệp upload |

**Cách thiết lập biến môi trường DB an toàn trong PowerShell (không lộ mật khẩu trong lịch sử lệnh):**

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_db"
$env:DB_USERNAME = "postgres"
$secPwd = Read-Host -AsSecureString "Nhap mat khau PostgreSQL"
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secPwd)
try { $env:DB_PASSWORD = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr) } finally { [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
```

---

## 6. Khởi tạo & Nạp Dữ liệu PostgreSQL 18

### Phân tách Database

- **`toeic_web_db`:** Database phát triển cục bộ (`DB_URL` mặc định).
- **`toeic_web_qa`:** Database riêng cho kiểm thử QA. Script `scripts/run_mock_expansion_qa_postgres.ps1` **chỉ thao tác trên database QA** (mặc định `toeic_web_qa`) và từ chối thực thi lên `toeic_web_db` để bảo vệ dữ liệu Dev.

### Bước 1: Kiểm tra & Tạo Database (chỉ tạo nếu chưa tồn tại)

```powershell
# Kiểm tra danh sách database hiện có
psql -U postgres -l

# Chỉ chạy lệnh CREATE DATABASE cho database nào CHƯA tồn tại:
psql -U postgres -c "CREATE DATABASE toeic_web_db;"
psql -U postgres -c "CREATE DATABASE toeic_web_qa;"
```

### Bước 2A: Nạp trên `toeic_web_qa` bằng PowerShell Runner (Khuyến nghị cho QA)

Script tự động kiểm tra kết nối, sao lưu `pg_dump` vào `backups/` trước khi ghi, nạp theo từng transaction, chạy lặp 2 lần kiểm tra idempotency 16 bảng và chạy 25 kiểm tra READ-ONLY:

```powershell
# Trường hợp 1: toeic_web_qa ĐÃ có sẵn schema + dữ liệu gốc GOTOEIC_MOCK_TEST_01
.\scripts\run_mock_expansion_qa_postgres.ps1

# Trường hợp 2: toeic_web_qa là database MỚI HOÀN TOÀN (chưa có bảng/dữ liệu Mock Test 01)
# KHÔNG dùng -BootstrapBase trên database đã có dữ liệu nếu không cần khởi tạo base lại.
.\scripts\run_mock_expansion_qa_postgres.ps1 -BootstrapBase
```

*(Mật khẩu được đọc từ `$env:PGPASSWORD`/`$env:DB_PASSWORD`, hoặc nhập an toàn qua bàn phím bằng `Read-Host -AsSecureString`.)*

### Bước 2B: Khởi tạo thủ công bằng `psql` (cho `toeic_web_db` hoặc nạp từng phần)

- **Nếu `<ten_db>` (`toeic_web_db` hoặc `toeic_web_qa`) là Database MỚI HOÀN TOÀN**, chạy tuần tự đúng thứ tự:

```powershell
psql -U postgres -d <ten_db> -v ON_ERROR_STOP=1 -f database/schema/gotoeic.sql
psql -U postgres -d <ten_db> -v ON_ERROR_STOP=1 -f database/seed/Data_TOEIC_Mau.sql
psql -U postgres -d <ten_db> -v ON_ERROR_STOP=1 -f database/seed/MockTest01_Full4Skills.sql
psql -U postgres -d <ten_db> -v ON_ERROR_STOP=1 -f database/seed/MockTest01_Split_LR_SW.sql
psql -U postgres -d <ten_db> -v ON_ERROR_STOP=1 -f database/seed/MockTest02_LR_SW.sql
```

- **Nếu `<ten_db>` ĐÃ TỒN TẠI và đã có dữ liệu trước đó**, không chạy lại toàn bộ chuỗi bootstrap khi không cần thiết; hãy sao lưu bằng `pg_dump` trước và chỉ chạy các file bổ sung chưa nạp (ví dụ `MockTest01_Split_LR_SW.sql`, `MockTest02_LR_SW.sql`). Khi kiểm tra hậu kiểm trên QA DB, chạy riêng file READ-ONLY:

```powershell
psql -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f scripts/mock_test_expansion_qa_verify.sql
```

> **Lưu ý:** Sau khi chạy `MockTest01_Split_LR_SW.sql` và `MockTest02_LR_SW.sql`, các đề tách/mới (`GOTOEIC_MOCK_TEST_01_LR`, `GOTOEIC_MOCK_TEST_01_SW`, `GOTOEIC_MOCK_TEST_02_LR`, `GOTOEIC_MOCK_TEST_02_SW`) và đề gốc lưu trữ (`GOTOEIC_MOCK_TEST_01`) đều ở trạng thái `is_public = FALSE`. Quản trị viên kiểm tra xong có thể bật công khai từng đề trong trang `/admin/exams`.

---

## 7. Chạy Ứng dụng & Kiểm thử

### 7.1 Chạy chế độ Development (2 Terminal PowerShell)

**Terminal 1 – Backend (`http://localhost:8080`):**

```powershell
cd backend
$env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_db"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "<mat_khau_cua_ban>"
.\mvnw.cmd spring-boot:run
```

**Terminal 2 – Frontend Vite Dev Server (`http://localhost:5173`):**

```powershell
cd frontend
npm install   # Chỉ cần chạy lần đầu hoặc khi package.json thay đổi
npm run dev   # Các lần tiếp theo chỉ cần chạy lệnh này
```

*(Vite tự động proxy toàn bộ request `/api/**` sang `http://localhost:8080`.)*

### 7.2 Build & Chạy Production trên một cổng (`http://localhost:8080`)

Chạy `npm run build` ở Frontend trước để xuất toàn bộ bundle React và thư mục media (`frontend/public/media/`) vào `backend/src/main/resources/static/`:

```powershell
# Bước 1: Build Frontend
cd frontend
npm install   # Bỏ qua nếu đã cài node_modules trước đó
npm run build

# Bước 2: Đóng gói Backend JAR
cd ..\backend
# Lệnh chuẩn (chạy kèm toàn bộ JUnit tests trước khi đóng gói):
.\mvnw.cmd clean package
# Hoặc đóng gói nhanh khi đã kiểm thử trước đó (bỏ qua JUnit tests):
# .\mvnw.cmd clean package -DskipTests

# Bước 3: Thiết lập biến DB trong CÙNG Terminal trước khi chạy JAR
$env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_db"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "<mat_khau_cua_ban>"
java -jar target\toeic-backend-0.0.1-SNAPSHOT.jar
```

Truy cập ứng dụng tại `http://localhost:8080` và tài liệu Swagger UI tại `http://localhost:8080/swagger-ui.html`.

### 7.3 Chạy Kiểm thử Tự động (Automated Tests)

Bộ JUnit backend sử dụng cơ sở dữ liệu H2 In-Memory (`MODE=PostgreSQL`), **không yêu cầu PostgreSQL đang chạy**:

```powershell
cd backend
.\mvnw.cmd test
```

---

## 8. Khởi tạo Tài khoản Quản trị & Học viên

File schema PostgreSQL [`database/schema/gotoeic.sql`](database/schema/gotoeic.sql) **không còn seed sẵn tài khoản hoặc mật khẩu mặc định yếu**. Khi khởi tạo môi trường mới:

- **Quản trị viên (`ADMIN`):** Thiết lập hai biến môi trường `BOOTSTRAP_ADMIN_EMAIL` và `BOOTSTRAP_ADMIN_PASSWORD` (tối thiểu 8 ký tự gồm cả chữ và số/ký tự đặc biệt, tùy chọn `BOOTSTRAP_ADMIN_NAME`) trước khi khởi chạy Backend. Thành phần [`AdminBootstrapInitializer`](backend/src/main/java/com/nhom5/toeicbackend/config/AdminBootstrapInitializer.java) sẽ tự động tạo tài khoản `ADMIN` bằng mật khẩu được băm `BCrypt` qua `PasswordEncoder` **chỉ khi tài khoản chưa tồn tại** (bỏ qua an toàn nếu thiếu biến môi trường hoặc tài khoản đã có trong database, không ghi đè mật khẩu cũ).
- **Học viên (`STUDENT`):** Người dùng tự đăng ký trực tiếp trên Website tại `/register` (`POST /api/auth/register`), hệ thống kiểm tra độ mạnh mật khẩu và băm `BCrypt` trước khi lưu vào PostgreSQL.

*(Không sử dụng dữ liệu test H2 [`backend/src/test/resources/data.sql`](backend/src/test/resources/data.sql) để import vào PostgreSQL thật.)*

---

## 9. Hạn chế Hiện tại & Công việc Tiếp theo

1. **Bộ đề Mock Test (`LR` & `SW`):** Hiện tại dự án đã hoàn thiện và có đầy đủ media thật (`60 MP3 + 13 JPG` mỗi bộ) cho **Mock Test 01** (gồm bản gốc và cặp tách `_LR`/`_SW`) và **Mock Test 02** (`_LR`/`_SW`). Các bộ **Mock Test 03–05** chưa triển khai do dịch vụ tạo ảnh đạt giới hạn quota (`429 RESOURCE_EXHAUSTED`, không dùng ảnh giả).
2. **Thống kê học viên chuyên sâu & Bảng xếp hạng:** Trang `/progress` hiện tổng hợp số liệu từ lịch sử làm bài cá nhân (`/api/history`); hai API `/api/stats/users/{id}` và `/api/leaderboard` chưa triển khai ở Backend.
3. **Gửi email SMTP bên ngoài:** Đã tích hợp `JavaMailSender` qua biến môi trường nhưng chưa kiểm thử gửi email end-to-end ra tài khoản Gmail thật nếu không cấu hình `MAIL_*` và App Password thực tế.
4. **Áp dụng PostgreSQL 18 trên `toeic_web_qa`:** Bộ script tách Mock Test 01 & nạp Mock Test 02 đã kiểm thử trên H2 `MODE=PostgreSQL` và sẵn sàng để người phụ trách chạy trực tiếp trên PostgreSQL QA (`toeic_web_qa`) bằng `scripts/run_mock_expansion_qa_postgres.ps1`.

---

## 10. Tài liệu Liên quan

- **OpenAPI & Postman:** [`docs/api/openapi.json`](docs/api/openapi.json) · [`docs/api/GoToeic.postman_collection.json`](docs/api/GoToeic.postman_collection.json)
- **Tài liệu QA & Kiểm thử:** [`docs/qa/KIEM_THU.md`](docs/qa/KIEM_THU.md) · [`docs/qa/QA_TEST_PLAN.md`](docs/qa/QA_TEST_PLAN.md) · [`docs/qa/QA_TEST_CASES.md`](docs/qa/QA_TEST_CASES.md) · [`docs/qa/QA_DEFECT_LOG.md`](docs/qa/QA_DEFECT_LOG.md)
- **Triển khai & Release:** [`docs/deployment/DEPLOYMENT_GUIDE.md`](docs/deployment/DEPLOYMENT_GUIDE.md) · [`docs/deployment/RELEASE_CHECKLIST.md`](docs/deployment/RELEASE_CHECKLIST.md)
- **Báo cáo dọn dẹp & cấu trúc:** [`docs/PROJECT_CLEANUP_REPORT.md`](docs/PROJECT_CLEANUP_REPORT.md)
