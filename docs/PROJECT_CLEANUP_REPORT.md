# PROJECT CLEANUP & STRUCTURE OPTIMIZATION REPORT – GOTOEIC

> **Ngày lập:** 11/12/2026  
> **Phạm vi:** Rà soát, dọn dẹp file thừa/trùng lặp, chuẩn hóa cấu trúc thư mục và tài liệu cài đặt cho **GoToeic – Website Ôn luyện & Thi thử TOEIC 4 Kỹ năng** (Client–Server).  
> **Nguyên tắc thực hiện:** **KHÔNG** thay đổi chức năng nghiệp vụ, API contract, phân quyền, Session/CSRF, schema/dữ liệu PostgreSQL 18 hay lịch sử Git. Toàn bộ kiểm thử tự động được chạy lại **sau lần chỉnh sửa cuối cùng**.

---

## A. Tóm tắt Kết quả Audit (Audit Summary)

1. **Kiến trúc & Công nghệ xác minh:**
   - **Backend (`backend/`):** Java `21` (`21.0.11`), Spring Boot `4.1.2` (`Spring WebMVC`, `JdbcTemplate`, `HttpSession`/`JSESSIONID`, `BCryptPasswordEncoder`, `X-CSRF-TOKEN`, Apache POI `5.3.0`, `spring-boot-starter-mail`, SpringDoc `3.2.0`), gồm **`82`** tệp nguồn chính và **`23`** lớp test JUnit 5/MockMvc chạy H2 `MODE=PostgreSQL`.
   - **Frontend (`frontend/`):** React `18.3.1`, Vite `6.4.6`, Tailwind CSS `3.4.19`, React Router `6.30.6`, `chart.js` `4.6.3`, `react-chartjs-2` `6.0.0`, `lucide-react` `0.469.0` (**`37`** tệp nguồn trong `frontend/src/`), biên dịch vào `backend/src/main/resources/static/` (**0** dependency dư thừa).
2. **Tệp thừa & cấu trúc cần dọn:**
   - Phát hiện `docs.zip` (`215,937 B` — bản nén trùng lặp các tài liệu cũ ở thư mục gốc), `frontend/.gitkeep` (`0 B` — placeholder sót lại), và `SubmitRequest.java` (`16` dòng — DTO legacy không có caller nào trong `src/main` hay `src/test`). *(Lưu ý: `AdminPendingModulePage.jsx` đã được dọn trước đó trong WP-8.)*
   - Toàn bộ tài liệu QA, API, Deployment, Báo cáo WP cũ và 2 file SQL seed lớn đang nằm phẳng lẫn lộn trong `docs/` và thư mục gốc, khó phân biệt vai trò khi thành viên mới clone repo.
3. **Bẫy clone & bảo mật cấu hình phát hiện:**
   - File `.gitignore` gốc trước đây có dòng `gotoeic.sql` làm ẩn luôn file schema khởi tạo chính thức nếu clone trên máy mới. Đã gỡ bỏ dòng này sau khi đưa schema về `database/schema/gotoeic.sql`, đồng thời vẫn giữ nguyên quy tắc ignore bí mật (`.env`, `.env.local`, `**/application-local.properties`, `backend/.gitignore:34 src/main/resources/application.properties`, `backups/`, `uploads/`, `backend/uploads/`).
   - Một số tài liệu QA và báo cáo nội bộ vẫn còn đường dẫn tuyệt đối máy phát triển (dạng URI cục bộ, thư mục workspace trên máy tác giả hoặc `<user-home>\.m2\...`) -> đã thay hoàn toàn bằng đường dẫn tương đối (`relative links`) và placeholder `<user-home>`.

---

## B. Danh sách Tệp Đã Xóa (Deleted Files)

| Đường dẫn cũ | Kích thước / Quy mô | Lý do xác nhận an toàn để xóa | Xác minh sau xóa |
|---|---:|---|---|
| `docs.zip` | `215,937 B` | Bản nén zip trùng lặp toàn bộ tài liệu cũ; toàn bộ tài liệu gốc đã được tổ chức rõ tại `docs/` | Không ảnh hưởng Backend/Frontend; `mvnw clean test` & `vite build` PASS |
| `frontend/.gitkeep` | `0 B` | Tệp giữ chỗ trống sót lại từ lúc khởi tạo thư mục `frontend/` (nay đã có `37` tệp nguồn + cấu hình) | Không có tham chiếu nào trong code/build |
| `backend/src/main/java/com/nhom5/toeicbackend/model/SubmitRequest.java` | `16` dòng | Model DTO legacy từ bản đầu, `0` import/caller trong cả `src/main` và `src/test` (`NopBaiController` sử dụng cấu trúc request/service hiện tại) | `.\mvnw.cmd clean test` biên dịch & chạy đạt `100/100 PASS` |

> **Các thành phần giữ nguyên có kiểm chứng (KHÔNG phải file rác):**
> - `frontend/public/media/toeic/` (`5` tệp `.svg`: `p1_airport.svg`, `p1_cafe.svg`, `p1_meeting.svg`, `p1_warehouse.svg`, `sw_office_desk.svg`) được seed trực tiếp trong `database/seed/Data_TOEIC_Mau.sql` -> **GIỮ NGUYÊN**.
> - `frontend/public/media/mock01/` (`73` tệp: `13` JPG + `60` MP3) phục vụ bộ đề chuẩn `GOTOEIC_MOCK_TEST_01` -> **GIỮ NGUYÊN**.
> - `backups/` (`4` file `.sql` sao lưu PostgreSQL 18 cục bộ, đã được `.gitignore` loại trừ) -> **GIỮ NGUYÊN**.
> - `backend/.idea/`, `backend/src/test/test.iml` là cấu hình IDE cục bộ của máy phát triển (không bị Git theo dõi theo `backend/.gitignore`) -> **KHÔNG ĐỤNG ĐẾN**.

---

## C. Danh sách Tệp Đã Di Chuyển & Sắp xếp lại (Moved / Reorganized Files)

Mọi file di chuyển đều được cập nhật đồng bộ đường dẫn tham chiếu trong JUnit test, PowerShell script và Markdown links:

| Đường dẫn cũ | Đường dẫn mới | Mục đích phân nhóm |
|---|---|---|
| `gotoeic.sql` | `database/schema/gotoeic.sql` | Tách rõ DDL Schema chuẩn 16 bảng PostgreSQL 18 |
| `docs/Data_TOEIC_Mau.sql` | `database/seed/Data_TOEIC_Mau.sql` | Gom toàn bộ SQL dữ liệu mẫu 4 kỹ năng vào `database/seed/` |
| `docs/MockTest01_Full4Skills.sql` | `database/seed/MockTest01_Full4Skills.sql` | Gom bộ đề chuẩn Mock Test 01 vào `database/seed/` |
| `docs/openapi.json` | `docs/api/openapi.json` | Nhóm đặc tả API & collection kiểm thử API vào `docs/api/` |
| `docs/GoToeic.postman_collection.json` | `docs/api/GoToeic.postman_collection.json` | Nhóm Postman Collection v2.1 hỗ trợ CSRF vào `docs/api/` |
| `docs/DEPLOYMENT_GUIDE.md` | `docs/deployment/DEPLOYMENT_GUIDE.md` | Tách riêng tài liệu cài đặt, biến môi trường, backup/restore |
| `docs/RELEASE_CHECKLIST.md` | `docs/deployment/RELEASE_CHECKLIST.md` | Tách riêng checklist nghiệm thu trước phát hành |
| `docs/KIEM_THU.md` | `docs/qa/KIEM_THU.md` | Gom cổng chỉ dẫn QA vào `docs/qa/` |
| `docs/QA_TEST_PLAN.md` | `docs/qa/QA_TEST_PLAN.md` | Gom kế hoạch & quy tắc handoff Tester vào `docs/qa/` |
| `docs/QA_TEST_CASES.md` | `docs/qa/QA_TEST_CASES.md` | Gom 52 test case thủ công (`NOT RUN`) vào `docs/qa/` |
| `docs/QA_DEFECT_LOG.md` | `docs/qa/QA_DEFECT_LOG.md` | Gom nhật ký defect WP-8 & mẫu bug vào `docs/qa/` |
| `docs/QA_TEST_EVIDENCE.md` | `docs/qa/QA_TEST_EVIDENCE.md` | Gom biên bản bằng chứng & sign-off Tester vào `docs/qa/` |
| `IMPLEMENTATION_STATUS.md` *(gốc)* | `docs/reports/IMPLEMENTATION_STATUS.md` | Giải phóng thư mục gốc; lưu vết tiến độ WP-1 -> WP-8 |
| `PROJECT_AUDIT.md` *(gốc)* | `docs/reports/PROJECT_AUDIT.md` | Giải phóng thư mục gốc; lưu vết audit ban đầu |
| `PROJECT_COMPLETION_ROADMAP.md` *(gốc)* | `docs/reports/PROJECT_COMPLETION_ROADMAP.md` | Giải phóng thư mục gốc; lộ trình 4 Phase / 8 WP |
| `REQUIREMENT_TRACEABILITY.md` *(gốc)* | `docs/reports/REQUIREMENT_TRACEABILITY.md` | Giải phóng thư mục gốc; ma trận đối chiếu UC & Tuần 1–6 |
| `WP4_PREFLIGHT_AUDIT.md` *(gốc)* | `docs/reports/WP4_PREFLIGHT_AUDIT.md` | Giải phóng thư mục gốc; báo cáo khảo sát WP-4 |

---

## D. Danh sách Tệp Đã Chỉnh sửa (Modified Files)

| Tệp đã sửa | Nội dung thay đổi | Lý do |
|---|---|---|
| `.gitignore` | Gỡ bỏ dòng `gotoeic.sql`; giữ nguyên `.env`, `.env.local`, `**/application-local.properties`, `backups/`, `uploads/`, `backend/uploads/` | Cho phép thành viên mới clone được `database/schema/gotoeic.sql` mà vẫn bảo vệ bí mật cục bộ |
| `README.md` | Chuẩn hóa thành tài liệu Quick Start duy nhất ở thư mục gốc (`165` dòng): cây thư mục mới, clone, env, DB, Vite build, Maven test | Dễ đọc, không phụ thuộc đường dẫn máy tác giả |
| `backend/src/test/java/com/nhom5/toeicbackend/Wp3DatabaseAndDatasetTest.java` | Trỏ đường dẫn đọc file SQL tới `database/schema/gotoeic.sql` và `database/seed/Data_TOEIC_Mau.sql` | Giữ test JUnit H2 hoạt động chính xác sau khi tách `database/` |
| `backend/src/test/java/com/nhom5/toeicbackend/MockTest01Full4SkillsTest.java` | Trỏ đường dẫn đọc seed tới `database/seed/MockTest01_Full4Skills.sql` | Đảm bảo bộ test Mock Test 01 4 kỹ năng chạy sạch |
| `backend/src/test/java/com/nhom5/toeicbackend/SwaggerDocTest.java` | Cập nhật vị trí đồng bộ `../docs/api/openapi.json` | Đảm bảo test đồng bộ OpenAPI spec luôn ghi đúng thư mục mới |
| `scripts/run_mock_test_01_postgres.ps1` | Cập nhật `$SchemaSql` -> `database\schema\gotoeic.sql`, `$SeedSql` -> `database\seed\MockTest01_Full4Skills.sql` | Giữ runner nạp/backup PostgreSQL 18 trỏ đúng đường dẫn |
| `scripts/run_wp3_postgres_migration.ps1` | Cập nhật `$SchemaSql` -> `database\schema\gotoeic.sql`, `$DatasetSql` -> `database\seed\Data_TOEIC_Mau.sql` | Giữ script verify/migration WP-3 hoạt động đúng |
| `docs/deployment/DEPLOYMENT_GUIDE.md` | Cập nhật lệnh `psql`, bản đồ tài liệu `docs/`, giữ hướng dẫn copy `application.properties.example` và placeholder `.env` | Phù hợp máy Windows 11 mới |
| `docs/deployment/RELEASE_CHECKLIST.md` | Cập nhật link sang `database/`, `docs/api/`, `docs/qa/`, `docs/PROJECT_CLEANUP_REPORT.md` | Đồng bộ đường dẫn handoff |
| `docs/qa/KIEM_THU.md`, `QA_TEST_PLAN.md`, `QA_TEST_CASES.md`, `QA_DEFECT_LOG.md`, `QA_TEST_EVIDENCE.md` | Cập nhật link tương đối (`../api/...`, `../deployment/...`), xóa đường dẫn cục bộ máy dev và URI tuyệt đối; giữ nguyên `52` case thủ công ở trạng thái `NOT RUN`; ghi nhận kết quả build/test sau cleanup vào `QA_TEST_EVIDENCE.md` | Tài liệu QA portable, trung thực, không dead link |
| `docs/reports/IMPLEMENTATION_STATUS.md`, `PROJECT_AUDIT.md`, `REQUIREMENT_TRACEABILITY.md`, `WP4_PREFLIGHT_AUDIT.md` | Chuyển các link URI tuyệt đối sang link tương đối `../../...` và đổi đường dẫn `.m2` cá nhân sang `<user-home>\.m2\...`; giữ nguyên nội dung lịch sử các WP và bổ sung dòng verification cuối ở `IMPLEMENTATION_STATUS.md` | Loại bỏ 100% đường dẫn cá nhân mà vẫn bảo toàn dấu vết báo cáo |
| `docs/PROJECT_CLEANUP_REPORT.md` | *(Tệp mới)* Tổng hợp báo cáo Audit, Cleanup & Hướng dẫn khởi động lại | Hoàn thiện hồ sơ bàn giao |

---

## E. Cấu trúc Thư mục Sau Tối ưu (Final Repository Structure)

*(Loại trừ `node_modules/`, `target/`, `.git/`, `backups/` cục bộ và các tệp asset tĩnh trong `media/mock01/` & `assets/` đã băm tên.)*

```text
gotoeic-web/
├── .env.example
├── .gitignore
├── README.md
├── backend/
│   ├── .mvn/
│   ├── mvnw / mvnw.cmd
│   ├── pom.xml
│   ├── uploads/                       # Runtime uploads (gitignored; tmp-import/ = 0 files)
│   └── src/
│       ├── main/java/com/nhom5/toeicbackend/   (82 files: config, controller, dao, dto, model, service)
│       ├── main/resources/
│       │   ├── application.properties.example
│       │   └── static/                # Vite React production build + media/mock01/ (73) + media/toeic/ (5)
│       └── test/
│           ├── java/com/nhom5/toeicbackend/    (23 test classes)
│           └── resources/             (application.properties [H2], schema.sql, data.sql)
├── database/
│   ├── schema/
│   │   └── gotoeic.sql                # Schema chuẩn 16 bảng PostgreSQL 18 + seed danh mục nền
│   └── seed/
│       ├── Data_TOEIC_Mau.sql         # 54 câu bổ sung 4 kỹ năng + Topic + Level
│       └── MockTest01_Full4Skills.sql # GOTOEIC_MOCK_TEST_01 (219 câu, 42 stimuli, 4 sections)
├── docs/
│   ├── PROJECT_CLEANUP_REPORT.md      # Báo cáo hiện tại
│   ├── api/
│   │   ├── GoToeic.postman_collection.json
│   │   └── openapi.json
│   ├── deployment/
│   │   ├── DEPLOYMENT_GUIDE.md
│   │   └── RELEASE_CHECKLIST.md
│   ├── qa/
│   │   ├── KIEM_THU.md
│   │   ├── QA_DEFECT_LOG.md
│   │   ├── QA_TEST_CASES.md
│   │   ├── QA_TEST_EVIDENCE.md
│   │   └── QA_TEST_PLAN.md
│   └── reports/
│       ├── IMPLEMENTATION_STATUS.md
│       ├── PROJECT_AUDIT.md
│       ├── PROJECT_COMPLETION_ROADMAP.md
│       ├── REQUIREMENT_TRACEABILITY.md
│       └── WP4_PREFLIGHT_AUDIT.md
├── frontend/
│   ├── index.html
│   ├── package.json & package-lock.json
│   ├── postcss.config.js / tailwind.config.js / vite.config.js
│   ├── public/media/
│   │   ├── mock01/                    (73 files: 13 JPG + 60 MP3)
│   │   └── toeic/                     (5 SVG files)
│   └── src/                           (37 files: App.jsx, api/, components/, contexts/, pages/, utils/)
└── scripts/
    ├── mock_test_01_verify_postgres.sql
    ├── run_mock_test_01_postgres.ps1
    ├── run_wp3_postgres_migration.ps1
    ├── wp3_post_verify_postgres.sql
    ├── wp3_precheck_postgres.sql
    └── wp3_remediate_postgres.sql
```

---

## F. Kết quả Kiểm chứng Sau Cleanup (Verification Results)

Toàn bộ các lệnh kiểm tra dưới đây được chạy trực tiếp sau khi hoàn tất xóa/di chuyển/cập nhật toàn bộ file:

| Hạng mục kiểm tra | Lệnh đã chạy thực tế | Kết quả quan sát được |
|---|---|---|
| **Frontend Vite Production Build** | `Set-Location frontend; npm run build` | **PASS (exit `0`, `4.47 s`)** — `1620` modules transformed, xuất ra `../backend/src/main/resources/static/`; main JS bundle `265.71 kB` (`80.31 kB` gzip), `AdminDashboardPage` chunk `222.54 kB`, **0** cảnh báo chunk `> 500 kB` |
| **Frontend Dependency Tree** | `Set-Location frontend; npm ls --depth=0` | **PASS (exit `0`)** — khớp 100% với `package.json` & `package-lock.json` (`react@18.3.1`, `react-dom@18.3.1`, `react-router-dom@6.30.6`, `vite@6.4.6`, `tailwindcss@3.4.19`, `chart.js@4.6.3`, `react-chartjs-2@6.0.0`, `lucide-react@0.469.0`) |
| **Backend Maven Clean + JUnit Suite** | `Set-Location backend; .\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"` | **PASS (`BUILD SUCCESS`, `57.723 s`)** — biên dịch `82` main `.java` & `23` test `.java` files trên JDK `21.0.11`; kết quả **`Tests run: 100, Failures: 0, Errors: 0, Skipped: 0`** (tự dùng `<argLine>` ByteBuddy từ `backend/pom.xml`; xác minh cả `Wp3DatabaseAndDatasetTest`, `MockTest01Full4SkillsTest`, `SwaggerDocTest` và `SpaRoutingTest` với bản static vừa build). *(Ghi chú: chạy thêm `-o "-Daether.syncContext.named.factory=noop"` do môi trường sandbox không nối mạng; trên máy thường chỉ cần `.\mvnw.cmd clean test`.)* |
| **Media & Temp File Integrity** | Quét đệ quy PowerShell `Get-ChildItem` | `frontend/public/media/mock01`: **`73`** tệp (`13` JPG + `60` MP3); `backend/src/main/resources/static/media/mock01`: **`73`** tệp; `media/toeic`: **`5`** SVG; `backend/uploads/tmp-import/`: **`0`** tệp tạm |
| **Absolute Path Hygiene Scan** | Quét đệ quy `.md`, `.ps1`, `.java`, `.js`, `.jsx` tìm đường dẫn tuyệt đối máy phát triển & URI nội bộ | **PASS (`0` matches)** trên toàn bộ mã nguồn, script và tài liệu |
| **Secret & `.gitignore` Hygiene** | `git ls-files` & `git check-ignore -v` | `.env`, `backend/src/main/resources/application.properties`, `backups/`, `backend/uploads/` đều được **ignore** đúng; không có file chứa mật khẩu thật nào bị Git theo dõi; `database/schema/gotoeic.sql` & `database/seed/*` không bị ignore khi clone mới |
| **PostgreSQL 18 Live & Chrome/Edge Manual QA** | *(Không thực thi SQL ghi dữ liệu hay chạy trình duyệt thủ công trong phiên cleanup)* | **`NOT RUN` / `NOT VERIFIED` tại phiên này** — `52` test case thủ công trong [`docs/qa/QA_TEST_CASES.md`](qa/QA_TEST_CASES.md) được giữ nguyên trạng thái `NOT RUN` chờ Tester |

---

## G. Bảo toàn Database & Dữ liệu Mock Test 01

- **PostgreSQL 18 Live:** Phiên audit & cleanup **không thực hiện** kết nối ghi dữ liệu, **không** `DROP`/`TRUNCATE`/`DELETE`, và **không** chạy lại migration/seed lên PostgreSQL thật.
- **Thư mục `backups/`:** Giữ nguyên toàn bộ `4` bản dump sao lưu trước WP-3 và trước Mock Test 01.
- **Bộ đề chuẩn `GOTOEIC_MOCK_TEST_01`:** Nguyên vẹn toàn bộ SQL seed (`database/seed/MockTest01_Full4Skills.sql` — `860,349 B`), **`219`** câu hỏi/task (`100L + 100R + 11S + 8W`), **`42`** stimuli, **`73`** file media (`13` JPG + `60` MP3) và **`4`** exam sections (đã xác minh lại toàn bộ quan hệ qua `MockTest01Full4SkillsTest` trên H2 `MODE=PostgreSQL`).

---

## H. Hướng dẫn Khởi động Nhanh cho Thành viên Mới (Windows 11)

Các bước đầy đủ cho một máy Windows 11 mới sau khi clone (chi tiết hơn xem [`README.md`](../README.md) và [`docs/deployment/DEPLOYMENT_GUIDE.md`](deployment/DEPLOYMENT_GUIDE.md)):

1. **Chuẩn bị môi trường:** Cài đặt **Java JDK 21**, **Node.js 24 LTS** (đã kiểm chứng trên `v24.14.0` / `npm 11.21.0`; Vite `6.4.6` hỗ trợ `^18.0.0 || ^20.0.0 || >=22.0.0`, tránh Node 18/20 EOL), và **PostgreSQL 18** (`psql`, `createdb`, `pg_dump`).
2. **Clone & cấu hình local (không commit bí mật lên Git):**
   ```powershell
   git clone <REPOSITORY_URL>
   cd gotoeic-web
   Copy-Item backend\src\main\resources\application.properties.example backend\src\main\resources\application.properties
   ```
   Thiết lập biến môi trường trong PowerShell chạy Backend (tham khảo placeholder tại [`.env.example`](../.env.example); dùng **`toeic_web_qa`** nếu chạy QA hoặc `toeic_web_db` nếu dev):
   ```powershell
   $env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_db"
   $env:DB_USERNAME = "<LOCAL_OR_QA_DB_USER>"
   $env:DB_PASSWORD = "<MAT_KHAU_POSTGRES_CUA_BAN>"
   $env:APP_ENV = "dev"
   ```
3. **Tạo CSDL mới & nạp Schema + Seed theo đúng thứ tự** *(chỉ dùng cho DB trống mới tạo — nếu lập `toeic_web_qa` ưu tiên restore từ backup hợp lệ trong [`DEPLOYMENT_GUIDE.md`](deployment/DEPLOYMENT_GUIDE.md))*:
   ```powershell
   createdb -h localhost -p 5432 -U postgres toeic_web_db
   $env:PGCLIENTENCODING = "UTF8"
   psql -h localhost -U postgres -d toeic_web_db -v ON_ERROR_STOP=1 -f database\schema\gotoeic.sql
   psql -h localhost -U postgres -d toeic_web_db -v ON_ERROR_STOP=1 -f database\seed\Data_TOEIC_Mau.sql
   psql -h localhost -U postgres -d toeic_web_db -v ON_ERROR_STOP=1 -f database\seed\MockTest01_Full4Skills.sql
   ```
   Sau khi web chạy, đăng ký tài khoản Admin mới qua `/register` rồi nâng quyền trong PostgreSQL:
   ```sql
   UPDATE users SET role = 'ADMIN', is_active = TRUE WHERE LOWER(email) = LOWER('<email_admin_cua_ban>');
   ```
4. **Cài đặt Frontend, Build Static & Chạy Automated Tests** *(từ thư mục gốc `gotoeic-web/`)*:
   ```powershell
   Set-Location frontend
   npm ci
   npm run build

   Set-Location ..\backend
   .\mvnw.cmd clean test
   Set-Location ..
   ```
5. **Khởi chạy Ứng dụng** *(Terminal 1 từ thư mục gốc `gotoeic-web/`, đảm bảo `$env:DB_*` đã đặt trong terminal này)*:
   ```powershell
   Set-Location backend
   .\mvnw.cmd spring-boot:run
   ```
   Truy cập ứng dụng tại **`http://localhost:8080`** (hoặc mở **Terminal 2** tại thư mục gốc `gotoeic-web/` chạy `Set-Location frontend; npm run dev` tại `http://localhost:5173` nếu cần hot-reload).
6. **Chạy Kiểm thử Thủ công (QA Handoff trên `toeic_web_qa`):** Mở [`docs/qa/KIEM_THU.md`](qa/KIEM_THU.md) -> đọc [`QA_TEST_PLAN.md`](qa/QA_TEST_PLAN.md) & [`QA_HANDOFF_VERIFICATION_REPORT.md`](qa/QA_HANDOFF_VERIFICATION_REPORT.md) -> thực hiện lần lượt `52` test case (`50` bắt buộc) trong [`QA_TEST_CASES.md`](qa/QA_TEST_CASES.md) trên Chrome/Edge + Postman Smoke Test (`docs/api/GoToeic.postman_collection.json`).
