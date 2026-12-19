# QA TEST PLAN & HUMAN TESTER HANDOFF – GOTOEIC (WP-8)

## 1. Mục tiêu kiểm thử (Testing Objectives)
- Xác minh toàn diện chất lượng chức năng, tích hợp Client–Server (`React 18 + Vite` <-> `Spring Boot 4.1.2 + HttpSession + CSRF` <-> `PostgreSQL 18`), bảo mật, hiệu năng và khả năng bàn giao của website **GoToeic**.
- Tách bạch rõ ràng:
  1. **Kiểm thử tự động (Automated QA):** Đã thực hiện bằng JUnit 5 / MockMvc (H2 `MODE=PostgreSQL`) và Vite Production Build.
  2. **Kiểm thử thủ công (Manual QA – Handoff cho Tester):** Do thành viên Tester thực hiện độc lập trên trình duyệt Chrome / Microsoft Edge kết nối Backend chạy **PostgreSQL 18 live**, nhằm xác nhận giao diện thực tế, luồng 4 kỹ năng TOEIC, Responsive và tương tác Postman.

---

## 2. Phạm vi kiểm thử (Scope)

### 2.1 Trong phạm vi (In-Scope)
- **Authentication & Account (WP-2, WP-4):** Đăng ký, đăng nhập, đăng xuất, duy trì phiên `JSESSIONID` qua F5, khóa brute-force `HTTP 429` sau 3 lần sai, CSRF `X-CSRF-TOKEN`, cập nhật hồ sơ, đổi mật khẩu, quên/đặt lại mật khẩu (Dev Link và cấu hình SMTP nếu được cấp).
- **Student Learning & Exam (WP-5, Mock Test 01):** Trang chủ công khai, tìm kiếm/lọc đề thi, thi thử `GOTOEIC_MOCK_TEST_01` đầy đủ 4 kỹ năng (100 Listening + 100 Reading + 11 Speaking + 8 Writing), luyện tập theo Part/Topic/Level, lưu nháp, thu âm Speaking & lưu nháp Writing, nộp bài tự động/thủ công, idempotency, xem lại đáp án/transcript/giải thích & lịch sử thi chi tiết.
- **Admin Management & Analytics / Import-Export (WP-6, WP-7):** Dashboard Analytics (`Chart.js`, lọc ngày/kỹ năng, xuất báo cáo), Quản lý Người dùng (`/admin/users`), Ngân hàng Câu hỏi (`/admin/questions`), Danh mục Part/Topic/Level (`/admin/categories`), Stimulus & Upload Media (`/admin/stimuli`, `/admin/media`), Biên soạn Đề thi & Sections & Công khai (`/admin/exams`), Import `.xlsx` 2 bước Preview/Confirm & Export `.xlsx`/`.csv`.
- **Security, Browser & Responsive:** Phân quyền Guest / STUDENT / ADMIN, ẩn đáp án đúng trước nộp bài, ẩn đề Private (`isPublic=false`), IDOR/CSRF/Formula Injection/Upload an toàn, Chrome & Edge trên Desktop (1920px, 1440px), Laptop (1366px), Tablet (~768px), Mobile (390px, 375px).

### 2.2 Ngoài phạm vi (Out-of-Scope)
- Ứng dụng di động native (Android/iOS/Expo/React Native — GoToeic là **Website only**).
- Nộp dữ liệu ETS 2023 có bản quyền hoặc phá hủy/reset CSDL PostgreSQL 18.
- Các tính năng WP-5 chưa triển khai: API `/api/stats/users/{id}` và `/api/leaderboard` Top 10 (đã ghi nhận rõ trên giao diện `ProgressPage.jsx`).

---

## 3. Môi trường & Công cụ kiểm thử
- **OS:** Windows 11
- **Backend Runtime:** Java 21, Spring Boot 4.1.2, `.\mvnw.cmd`, port `8080`
- **Database (Automated):** H2 in-memory (`MODE=PostgreSQL`)
- **Database (Development — KHÔNG dùng chạy QA ghi dữ liệu):** PostgreSQL 18 `toeic_web_db`
- **Database (Manual QA — Bắt buộc tách riêng):** PostgreSQL 18 **`toeic_web_qa`** (khôi phục từ backup hợp lệ hoặc khởi tạo mới có đủ 16 bảng & `GOTOEIC_MOCK_TEST_01`)
- **Frontend:** React 18.3.1, Vite 6.4.6, Tailwind CSS 3.4.19 (`http://localhost:8080` phục vụ static build hoặc `http://localhost:5173` dev proxy; build kiểm chứng trên Node.js `v24.14.0` / `npm 11.21.0`)
- **Trình duyệt thủ công:** Google Chrome (mới nhất) & Microsoft Edge (mới nhất) + Chrome DevTools Device Toolbar
- **API Tool:** Postman (sử dụng [`docs/api/GoToeic.postman_collection.json`](../api/GoToeic.postman_collection.json) — bộ **API Smoke Test** 29 request) & Swagger UI (`/swagger-ui.html`) / [`docs/api/openapi.json`](../api/openapi.json)

---

## 4. Quy định Database QA, Dữ liệu & Tài khoản Test (Handoff Rules cho Tester)

### 4.1 Phân tách Database Development vs Database QA (BẮT BUỘC)

| Database | Mục đích | Quy tắc cho QA Tester |
|---|---|---|
| `toeic_web_db` | Database phát triển cá nhân (Dev) | **CẤM** trỏ Backend QA, Postman hoặc thao tác tạo/sửa/xóa QA vào DB này. Chỉ dùng `pg_dump` read-only để sao chép sang QA khi được chủ dự án cho phép. |
| **`toeic_web_qa`** | Database dành riêng cho kiểm thử QA | **BẮT BUỘC** sử dụng cho toàn bộ 52 test case thủ công & Postman Smoke Test. |

> **Cảnh báo cấu hình mặc định:** Trong `backend/src/main/resources/application.properties.example`, giá trị fallback khi thiếu `DB_URL` là `jdbc:postgresql://localhost:5432/toeic_web_db`. Tester **bắt buộc** khai báo biến môi trường `$env:DB_URL` trỏ sang `toeic_web_qa` trong terminal chạy Backend (hoặc chỉnh trong file local gitignored `backend/src/main/resources/application.properties`).

**Quy trình 6 bước chuẩn bị Database QA (`toeic_web_qa`):**
1. **Chụp Backup nguồn sạch (Read-only `pg_dump`)** từ database mẫu hợp lệ đã được phê duyệt (hoặc dùng bản dump chuẩn trong `backups/` nếu đã có sẵn dữ liệu WP-3 + Mock Test 01).
2. **Tạo & Khôi phục vào `toeic_web_qa`:**
   ```powershell
   createdb -h localhost -p 5432 -U postgres toeic_web_qa
   $env:PGCLIENTENCODING = "UTF8"
   psql -h localhost -p 5432 -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f ".\backups\<ten_file_backup_sach>.sql"
   ```
   *(Chỉ khi `toeic_web_qa` là database **trống mới tạo** và không có file backup sạch, mới chạy lần lượt 3 file SQL: `database\schema\gotoeic.sql` -> `database\seed\Data_TOEIC_Mau.sql` -> `database\seed\MockTest01_Full4Skills.sql` — xem chi tiết tại [DEPLOYMENT_GUIDE.md](../deployment/DEPLOYMENT_GUIDE.md).)*
3. **Kiểm tra schema & dữ liệu `GOTOEIC_MOCK_TEST_01` trên `toeic_web_qa` (READ-ONLY):** Xác minh đủ `16` bảng và đề `GOTOEIC_MOCK_TEST_01` có `219` câu hỏi, `42` stimuli, `4` sections.
4. **Cấu hình Backend trỏ đúng `toeic_web_qa` và xác minh kết nối trước khi test:**
   ```powershell
   $env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_qa"
   $env:DB_USERNAME = "<QA_DATABASE_USER>"
   $env:DB_PASSWORD = "<QA_DATABASE_PASSWORD>"
   $env:APP_ENV = "dev"
   ```
   Xác nhận lại `Write-Host $env:DB_URL` trong đúng terminal khởi động Backend và kiểm tra bằng `psql` xem kết nối JDBC của Backend đang mở trên `toeic_web_qa` (`SELECT datname, usename FROM pg_stat_activity WHERE datname IN ('toeic_web_db', 'toeic_web_qa');`).
5. **Thực hiện kiểm thử bằng tài khoản QA** (`student_qa@example.com`, `admin_qa@example.com`, dữ liệu tiền tố `QA_`).
6. **Ghi nhận biến động dữ liệu sau QA** vào mục 2.1 của [QA_TEST_EVIDENCE.md](QA_TEST_EVIDENCE.md) (số user/question/exam/result phát sinh trên `toeic_web_qa` và xác nhận `GOTOEIC_MOCK_TEST_01` không đổi).

### 4.2 Quy tắc BẢO TOÀN DỮ LIỆU (BẮT BUỘC TUÂN THỦ)
1. **TUYỆT ĐỐI KHÔNG** sử dụng `toeic_web_db` cho kiểm thử ghi dữ liệu, **KHÔNG** `DROP`/`TRUNCATE`/`DELETE` toàn bảng hoặc chạy lại `database/schema/gotoeic.sql` / `database/seed/MockTest01_Full4Skills.sql` trên database đang có dữ liệu.
2. **TUYỆT ĐỐI KHÔNG** chỉnh sửa, ẩn (`isPublic=false`), xóa câu hỏi hoặc thay đổi Section của đề mẫu **`GOTOEIC_MOCK_TEST_01`**.
3. Chỉ **ĐỌC và LÀM BÀI THỬ** trên Mock Test 01; mọi thao tác CRUD tạo mới/sửa/xóa ở Admin **chỉ được thực hiện trên dữ liệu test tự tạo mới** (dùng tiền tố mã `QA_...`, ví dụ câu hỏi `QA_IMP_01`, đề thi `QA_EXAM_01`).
4. Mọi dữ liệu test thêm qua Excel Import bắt buộc là **nội dung synthetic tự viết**, không dùng nội dung bản quyền ETS 2023 và không dùng tiền tố `MT01_`.

### 4.3 Yêu cầu Tài khoản kiểm thử
- **Không lưu mật khẩu thật, cookie phiên hay SMTP secret vào báo cáo/ảnh chụp.**
- Tester cần chuẩn bị (hoặc được cấp nội bộ qua kênh bảo mật) 3 nhóm phiên làm việc trên `toeic_web_qa`:
  1. **Guest:** Trình duyệt Ẩn danh (Incognito) chưa đăng nhập.
  2. **Student Account (`ROLE=STUDENT`):** Đăng ký mới trực tiếp qua màn hình `/register` (ví dụ `qa_student_01@example.com`, mật khẩu `>= 8` ký tự tự đặt).
  3. **Admin Account (`ROLE=ADMIN`):** Đăng ký qua `/register` trên `toeic_web_qa` rồi quản trị DB chạy SQL nâng quyền trên `toeic_web_qa` (xem [DEPLOYMENT_GUIDE.md](../deployment/DEPLOYMENT_GUIDE.md)). Không dùng lại thông tin cá nhân/mật khẩu thật của thành viên khác.

---

## 5. Thứ tự thực thi khuyến nghị cho Tester

```
[Bước 0] Tạo / Restore PostgreSQL QA Database riêng (toeic_web_qa) & Kiểm tra kết nối Backend -> toeic_web_qa (xem mục 4.1 & ../deployment/DEPLOYMENT_GUIDE.md)
   │
   ▼
[Bước 1] Khởi động Backend (:8080 trỏ toeic_web_qa) + Frontend (:8080 static hoặc :5173 dev proxy)
   │
   ▼
[Bước 2] Smoke & Auth/Security: Guest vs Register vs Login vs Brute-force 429 vs CSRF (TC-AUTH-*, TC-SEC-01..05)
   │
   ▼
[Bước 3] Student Luồng 4 Kỹ năng & Mock Test 01 READ-ONLY + Nộp bài + History (TC-STU-01..12)
   │
   ▼
[Bước 4] Admin Console (Users -> Categories -> Stimuli/Media -> Questions -> Exams tạo mới [KHÔNG sửa MT01] -> Analytics -> Import/Export) (TC-ADM-01..12)
   │
   ▼
[Bước 5] Bảo mật nâng cao & Postman API Smoke Test Runner (TC-SEC-06..10)
   │
   ▼
[Bước 6] Chrome / Edge Cross-Browser & Responsive Viewports 1920 -> 375px (TC-UI-01..08)
   │
   ▼
[Bước 7] Ghi Actual Result, biến động dữ liệu toeic_web_qa & bằng chứng vào QA_TEST_CASES.md / QA_TEST_EVIDENCE.md; log lỗi vào QA_DEFECT_LOG.md
```

---

## 6. Tiêu chí Đầu vào & Đầu ra (Entry & Exit Criteria)

### Entry Criteria (Đã đạt trước bàn giao Tester)
- Toàn bộ JUnit suite chạy sạch đạt `100% PASS` (`Failures=0, Errors=0, Skipped=0`).
- `npm run build` (`vite build`) thành công exit code `0`.
- Không còn defect mức **Critical** hoặc **High** chưa xử lý trong codebase.
- Postman Collection, QA Test Cases và Deployment Guide đã hoàn chỉnh.

### Exit Criteria (Để nghiệm thu & đóng WP-8 hoàn toàn)
Tổng số kịch bản trong `QA_TEST_CASES.md` là **`52` test case**, phân tách rành mạch:
- **By Priority:** `26` Critical + `20` High (= `46` Critical/High) + `5` Medium + `1` Low.
- **By Requirement Tier:** **`50` Bắt buộc (`Mandatory`)** [`26` Critical + `20` High + `4` Medium: `TC-STU-12`, `TC-UI-05`, `TC-UI-06`, `TC-UI-08`] + **`1` Điều kiện (`Optional / Khi có SMTP`)** [`TC-AUTH-10`, Medium] + **`1` Khuyến nghị (`Recommended`)** [`TC-UI-07`, Low].

Điều kiện nghiệm thu bắt buộc:
1. Thực thi **100% (`50 / 50`) test case được đánh dấu `Bắt buộc: Có`** trên trình duyệt Chrome & Edge kết nối **`toeic_web_qa`** (không nhầm lẫn với 46 case Critical/High).
2. **`TC-AUTH-10`** (`Khi có SMTP`): thực hiện khi môi trường có cấu hình Gmail SMTP thật; nếu chưa cấu hình SMTP thật, ghi rõ `BLOCKED` / `NOT RUN` kèm lý do và **không** đánh dấu SMTP thật đã verified.
3. **`TC-UI-07`** (`Khuyến nghị`): thực hiện kiểm tra điều hướng bàn phím và ghi rõ trạng thái thực tế (`PASS` / `FAIL` / `NOT RUN`).
4. **0 lỗi Critical** và **0 lỗi High** còn mở mà chưa sửa hoặc chưa có xác nhận chấp nhận rủi ro bằng văn bản từ Chủ dự án.
5. Mọi test case gặp lỗi phải được ghi nhận đầy đủ vào [`QA_DEFECT_LOG.md`](QA_DEFECT_LOG.md) với mã `BUG-Txx`.
6. Mọi defect sau khi khắc phục phải có kết quả **Retest** đạt trên phiên bản build & DB QA.
7. Cơ sở dữ liệu PostgreSQL 18 QA (`toeic_web_qa`) được xác minh thực tế tương thích và bảo toàn nguyên vẹn `GOTOEIC_MOCK_TEST_01` (`219 câu`, `42 stimuli`, `73 media`, `4 sections`), đồng thời không ảnh hưởng `toeic_web_db`.
8. [`RELEASE_CHECKLIST.md`](../deployment/RELEASE_CHECKLIST.md) chỉ được đánh dấu hoàn tất dựa trên bằng chứng thực tế trong [`QA_TEST_EVIDENCE.md`](QA_TEST_EVIDENCE.md) (không đánh dấu dựa trên giả định hoặc chạy H2).

---

## 7. Vai trò & Trách nhiệm
- **Kỹ sư phát triển / QA Tự động (Developer):** Khắc phục defect xác nhận trong code, duy trì JUnit/MockMvc & Vite build, soạn tài liệu hướng dẫn cài đặt, Postman và bộ test case chi tiết.
- **QA Tester (Thành viên thực hiện kiểm thử thủ công):** Cài đặt theo [`docs/deployment/DEPLOYMENT_GUIDE.md`](../deployment/DEPLOYMENT_GUIDE.md), chạy toàn bộ các test case bắt buộc trên Chrome/Edge + PostgreSQL 18 + Postman, đính kèm bằng chứng màn hình, mở bug log khi phát hiện lỗi và ký xác nhận vào `QA_TEST_EVIDENCE.md` & [`../deployment/RELEASE_CHECKLIST.md`](../deployment/RELEASE_CHECKLIST.md).
- **Chủ dự án (Project Owner):** Phê duyệt kết quả kiểm thử và quyết định bàn giao / phát hành.
