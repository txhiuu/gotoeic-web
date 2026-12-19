# QA HANDOFF VERIFICATION REPORT – GOTOEIC (WP-8.1)

> **Ngày lập:** 11/12/2026  
> **Vai trò thực hiện:** Senior QA Engineer & Technical Documentation Engineer  
> **Mục tiêu:** Rà soát và chuẩn hóa toàn bộ tài liệu QA, Postman Collection, OpenAPI Specification, hướng dẫn cài đặt & quy trình cô lập Database QA (`toeic_web_qa`) trước khi bàn giao cho **QA Tester** thực hiện kiểm thử thủ công.  
> **Nguyên tắc tuân thủ:** Không thay đổi business logic Backend/Frontend, không thao tác Git (`add/commit/push`), không chạy SQL ghi dữ liệu trên PostgreSQL live, không lưu secret, giữ nguyên **`52/52`** test case thủ công ở trạng thái **`NOT RUN`**.

---

## A. Executive Summary

- **Phạm vi đã kiểm tra:** Toàn bộ `11` tệp/cụm tài liệu mục tiêu (`README.md`, `.env.example`, `docs/PROJECT_CLEANUP_REPORT.md`, `docs/api/GoToeic.postman_collection.json`, `docs/api/openapi.json`, `docs/deployment/DEPLOYMENT_GUIDE.md`, `docs/deployment/RELEASE_CHECKLIST.md`, `docs/qa/{KIEM_THU,QA_TEST_PLAN,QA_TEST_CASES,QA_DEFECT_LOG,QA_TEST_EVIDENCE}.md`) đối chiếu trực tiếp với source code Java 21 / Spring Boot `4.1.2` và React `18.3.1` / Vite `6.4.6`.
- **Các vấn đề quan trọng đã phát hiện & xử lý trong tài liệu/API specs:**
  1. **Rủi ro ghi nhầm vào DB phát triển (`toeic_web_db`):** Toàn bộ tài liệu cũ dùng chung `toeic_web_db` cho cả Dev và QA, và `application.properties.example` mặc định fallback `DB_URL` về `toeic_web_db` -> đã phân tách dứt khoát **`toeic_web_db` (Dev)** vs **`toeic_web_qa` (QA)** kèm quy trình 6 bước backup/restore và xác minh kết nối JDBC.
  2. **Lỗi logic luồng Postman Collection:** Request `1.6 Logout` nằm ở cuối Folder 1 khiến Folder 2 (`GET /api/history`, `/details`) bị `401` khi chạy Runner; `POST /api/practice/start` hardcode `"examId": 1`; `GET /api/history?userId={{userId}}` truyền `userId` không cần thiết khi Backend đã đọc `@SessionAttribute("userId")`; thiếu request `POST /api/exam/submit` + kiểm tra idempotency `submissionId` và phụ thuộc async callback CSRF dễ race -> đã tái cấu trúc thành **29 request API Smoke Test** chạy tuần tự an toàn trên `toeic_web_qa`.
  3. **Thiếu mô tả bảo mật trong OpenAPI (`docs/api/openapi.json`):** Spec trước đây không có `components.securitySchemes` cho `JSESSIONID` cookie & header `X-CSRF-TOKEN` -> đã bổ sung đầy đủ `sessionAuth` và `csrfToken` cho `100` operations trên `78` paths.
  4. **Lệch tiêu chí nghiệm thu & chi tiết test case:** `QA_TEST_PLAN.md` và `RELEASE_CHECKLIST.md` trước đây ghi `"100% Critical & High"` (`46` case), trong khi `QA_TEST_CASES.md` quy định **`50` case `Bắt buộc: Có`** (`26` Critical + `20` High + `4` Medium); đồng thời điều chỉnh `TC-AUTH-08`, `TC-STU-09` (tách FE double-click vs BE `submissionId` idempotency), `TC-SEC-02`, `TC-SEC-04`, `TC-SEC-06` (`MediaController`/Firewall thay cho `AdminInterceptor`), và `TC-SEC-10`.
  5. **Phiên bản Node.js & lỗi chuyển thư mục PowerShell:** Cập nhật yêu cầu từ `Node.js 18+/20+ LTS` (hết/sắp hết vòng đời hỗ trợ) sang **`Node.js 24 LTS`** (đã kiểm chứng trên `v24.14.0` / `npm 11.21.0`), sửa lỗi chuyển thư mục liên tiếp `cd backend` -> `cd frontend`, bổ sung cảnh báo `wp3_remediate_postgres.sql`, least-privilege DB user, và bảng Cookie/HTTPS Production.
- **Trạng thái WP-8.1:** Hoàn tất chuẩn hóa hồ sơ bàn giao (`READY FOR TESTER HANDOFF`), **`52/52` test case giữ nguyên `NOT RUN`**, **`NOT READY FOR PRODUCTION`**.

---

## B. Documentation & API Spec Changes

| Tệp đã cập nhật | Nội dung thay đổi | Lý do |
|---|---|---|
| [`docs/api/GoToeic.postman_collection.json`](../api/GoToeic.postman_collection.json) | Chuẩn hóa thành `29` request Smoke Test (`Folder 0 -> 3`), giữ `10` biến (bỏ `userId` thừa), dùng placeholder mật khẩu, `examId: {{examId}}` trong Practice, bỏ `?userId=` ở `GET /api/history`, chuyển `Logout Student` về `2.8`, thêm bước đồng bộ `GET /api/auth/csrf` sau Login/Logout (`1.3`, `2.9`, `3.2`), bổ sung `2.4 Submit Practice Attempt` & `2.5 Verify Idempotent Replay`, bổ sung `0.3 Invalid CSRF 403` | Đảm bảo Collection Runner chạy thông suốt trên `toeic_web_qa`, phản ánh đúng Session/CSRF/Idempotency và không hard-code ID |
| [`docs/api/openapi.json`](../api/openapi.json) | Thêm `components.securitySchemes` (`sessionAuth`: `cookie JSESSIONID`, `csrfToken`: `header X-CSRF-TOKEN` kèm chú thích chỉ chống CSRF, không phải xác thực danh tính), bỏ global `security`, gắn `security[]` & `x-required-role` chính xác cho toàn bộ `100` operations (`78` paths) dựa trên Controller & Interceptor thực tế | Tài liệu hóa đầy đủ cơ chế Session & CSRF mà vẫn giữ nguyên contract API & công khai các endpoint Public |
| [`docs/qa/QA_TEST_PLAN.md`](QA_TEST_PLAN.md) | Thêm mục **4.1 Phân tách & Quy trình 6 bước `toeic_web_qa` vs `toeic_web_db`**, cảnh báo default fallback của `application.properties.example`, cập nhật Postman Smoke Test (`29` requests), đồng bộ **8 quy tắc Exit Criteria** và số lượng `50` Mandatory / `1` SMTP / `1` Recommended / `26` Critical / `20` High | Bảo vệ `toeic_web_db` và thống nhất tiêu chí nghiệm thu |
| [`docs/qa/QA_TEST_CASES.md`](QA_TEST_CASES.md) | Bổ sung ghi chú `toeic_web_qa` & cơ cấu `52` case ở đầu file; chuẩn hóa chi tiết `TC-AUTH-08` (HTTP `400`), `TC-STU-09` (tách A: FE double-click, B: BE `submissionId` idempotency + kiểm tra DB `toeic_web_qa`, C: `autoSubmit`), `TC-SEC-02`, `TC-SEC-04` (thêm `PUT /api/auth/profile`), `TC-SEC-06` (`Spring HttpFirewall / MediaController`), `TC-SEC-10` (Postman Smoke Test 29 request trên `toeic_web_qa`); giữ nguyên **`52/52 NOT RUN`** | Đảm bảo Expected Result khớp 100% mã nguồn thực tế & an toàn dữ liệu |
| [`docs/qa/QA_TEST_EVIDENCE.md`](QA_TEST_EVIDENCE.md) | Chỉ rõ bảng toàn vẹn áp dụng cho `toeic_web_qa`, thêm **Mục 2.1 Nhật ký xác minh `DB_URL` / `pg_stat_activity` & biến động dữ liệu QA**, tách chi tiết đếm Mandatory (`0/50`), Conditional (`TC-AUTH-10`), Recommended (`TC-UI-07`) ở mục Sign-Off, ghi nhận kết quả build/test mới nhất ở Mục 1 | Bằng chứng QA minh bạch, truy vết được DB QA thực tế |
| [`docs/qa/QA_DEFECT_LOG.md`](QA_DEFECT_LOG.md) | Bổ sung ghi nhận `ENV-004` (Cookie `Secure=true` & HTTPS chưa cấu hình cho Production) và `DOC-001` (`OpenApiConfig.java` chưa phát sinh động `securitySchemes` tại `/v3/api-docs`) | Ghi nhận lỗi/thiếu sót ở source/config mà không tự ý sửa Java code |
| [`docs/qa/KIEM_THU.md`](KIEM_THU.md) | Cập nhật hướng dẫn trỏ `toeic_web_qa`, dẫn link `QA_HANDOFF_VERIFICATION_REPORT.md`, mô tả chính xác OpenAPI (`100` operations + security schemes) và Postman (`29` requests Smoke Test) | Nhất quán cổng thông tin QA |
| [`docs/deployment/DEPLOYMENT_GUIDE.md`](../deployment/DEPLOYMENT_GUIDE.md) | Cập nhật **Node.js 24 LTS** (`v24.14.0`), khuyến nghị tài khoản DB quyền tối thiểu, thêm **2.1 Cookie Security (`Local HTTP` / `QA` / `Production HTTPS`)**, tách rõ `3.1` (`toeic_web_qa` restore từ backup) vs `3.2` (khởi tạo DB trống), thêm **3.3 Cảnh báo `scripts/wp3_remediate_postgres.sql`**, sửa toàn bộ lệnh PowerShell tránh lỗi `backend\backend` / `backend\frontend` | Dễ cài đặt lại trên Windows 11 mới, an toàn cho Dev DB và Production |
| [`docs/deployment/RELEASE_CHECKLIST.md`](../deployment/RELEASE_CHECKLIST.md) | Đồng bộ `50/50` Mandatory test cases (`26` Critical, `20` High, `4` Medium), `TC-AUTH-10` (SMTP), `TC-UI-07` (Recommended), kiểm chứng `toeic_web_qa`, Postman `29`-request Smoke Test, yêu cầu Production HTTPS + Cookie `Secure`, và `NOT READY FOR PRODUCTION` | Khớp 100% Exit Criteria với `QA_TEST_PLAN.md` |
| [`README.md`](../../README.md) & [`.env.example`](../../.env.example) | Cập nhật phiên bản lockfile FE (`Vite 6.4.6`, `Tailwind 3.4.19`, `React Router 6.30.6`), `Node.js 24 LTS`, phân tách `toeic_web_db` vs `toeic_web_qa`, sửa PowerShell Terminal 1/2 & cwd, thêm **Mục 10 Bảng Trạng thái Thực tế (Implementation vs Auto vs Manual)** không quảng bá quá phạm vi; bỏ user mặc định `postgres` ở `.env.example` | Phản ánh trung thực dự án cho thành viên mới clone |
| [`docs/PROJECT_CLEANUP_REPORT.md`](../PROJECT_CLEANUP_REPORT.md) | Đồng bộ `Node.js 24 LTS` & tham chiếu `toeic_web_qa` + link `QA_HANDOFF_VERIFICATION_REPORT.md` ở Mục H bước 6 | Không mâu thuẫn chéo giữa các báo cáo |
| [`docs/qa/QA_HANDOFF_VERIFICATION_REPORT.md`](QA_HANDOFF_VERIFICATION_REPORT.md) | *(Tệp mới)* Báo cáo xác minh bàn giao WP-8.1 | Hoàn tất tiêu chí WP-8.1 |

---

## C. Postman Collection Verification (`docs/api/GoToeic.postman_collection.json`)

- **Schema:** Postman Collection v2.1.0 (`https://schema.getpostman.com/json/collection/v2.1.0/collection.json`), parse JSON thành công (**0** lỗi cú pháp).
- **Tổng số request:** **`29` requests** chia `4` thư mục chạy tuần tự (`0 -> 1 -> 2 -> 3`):
  1. **Folder 0 (`3` requests):** `0.1 Get CSRF Token` (`GET /api/auth/csrf`), `0.2 Login without CSRF -> 403`, `0.3 Login with Invalid CSRF -> 403`.
  2. **Folder 1 (`7` requests):** `1.1 Register Student`, `1.2 Login Student`, `1.3 Refresh CSRF Token After Login`, `1.4 GET /api/auth/me`, `1.5 GET /api/auth/profile`, `1.6 PUT /api/auth/profile`, `1.7 Forgot Password Anti-Enumeration`.
  3. **Folder 2 (`9` requests):** `2.1 List Public Exams` (tự lưu `{{examId}}`), `2.2 Get Exam Detail Masked`, `2.3 Start Practice` (`"examId": {{examId}}`, tự lưu `{{questionId}}`), `2.4 Submit Practice` (Pre-request sinh `{{submissionId}}`, lưu `{{historyId}}`), `2.5 Verify Idempotent Replay` (`duplicateIgnored: true`, cùng `resultId`), `2.6 GET /api/history` (dựa trên `HttpSession`, **đã bỏ `?userId={{userId}}`**), `2.7 GET /api/history/{{historyId}}/details`, `2.8 Logout Student`, `2.9 Refresh Anonymous CSRF Token`.
  4. **Folder 3 (`10` requests):** `3.1 Login Admin`, `3.2 Refresh Admin CSRF Token`, `3.3 GET /api/users`, `3.4 GET /api/admin/questions/paged`, `3.5 GET /api/admin/exams`, `3.6 GET /api/admin/analytics/summary`, `3.7 GET /api/admin/import-export/template`, `3.8 GET /api/admin/export/questions?format=csv`, `3.9 GET /api/admin/export/analytics?format=xlsx`, `3.10 Logout Admin`.
- **Biến môi trường (`10` variables — không chứa secret, không biến dư thừa):** `baseUrl`, `csrfToken`, `studentEmail`, `studentPassword` (`<QA_STUDENT_PASSWORD>`), `adminEmail`, `adminPassword` (`<QA_ADMIN_PASSWORD>`), `examId`, `questionId`, `submissionId`, `historyId`. Toàn bộ `{{...}}` trong URL/Header/Body đều đã khai báo.
- **Quy trình Session & CSRF:** Đã kiểm chứng khớp `AuthSessionHelper`, `AuthController` và `CsrfInterceptor`: `GET /api/auth/csrf` -> nhận `JSESSIONID` & `csrfToken` -> gửi `X-CSRF-TOKEN` -> sau `Login`/`Logout` thực hiện bước `Refresh CSRF Token` đồng bộ nhằm tránh race condition của async script trong Runner.
- **Giới hạn Smoke Test (Không thổi phồng độ phủ):** Collection chỉ phủ **`29` request Smoke Test**, chưa bao gồm **71** operation còn lại của OpenAPI (Speaking audio multipart upload `POST /api/exam/speaking/upload-recording`, Writing draft/exam draft sync, Admin CRUD ghi Category/Question/Stimulus/Media/Exam/Users Lock, Import Validate/Confirm, alias tiếng Việt `/api/dangnhap/*`, `/api/nopbai/*`, đổi/reset mật khẩu). Các luồng đó được phủ bằng `100` JUnit tests và bộ `52` test case thủ công trong `QA_TEST_CASES.md`.

---

## D. OpenAPI Verification (`docs/api/openapi.json`)

- **Phiên bản:** OpenAPI `3.1.0`, `info.version = "2.0.0"`, **`78` paths**, **`100` operations** (JSON hợp lệ, `0` schema/security ref lỗi).
- **Security Schemes đã khai báo tại `components.securitySchemes`:**
  - `sessionAuth`: `type: apiKey`, `in: cookie`, `name: JSESSIONID` (xác thực phiên người dùng `HttpSession`).
  - `csrfToken`: `type: apiKey`, `in: header`, `name: X-CSRF-TOKEN` (cơ chế chống CSRF cho HTTP mutations dưới `/api/**`, ghi rõ **không phải xác thực danh tính**).
- **Phân bổ xác thực trên `100` operations (không áp đặt security toàn cục ở root):**
  - `Public GET` (`security: []`, `x-required-role: PUBLIC`): **`10`** operations (`/api/auth/csrf`, `/api/auth/reset-password/validate`, `/api/exams`, `/api/exams/{id}`, `/api/exam/info/{id}` + aliases, `/api/categories/public`, `/api/media/files/{fileName}`).
  - `Public/Admin Optional Session GET` (`security: [{}, {sessionAuth: []}]`, `x-required-role: PUBLIC_MASKED_OR_ADMIN`): **`2`** operations (`GET /api/questions`, `GET /api/questions/{id}`).
  - `Anonymous/Public CSRF Mutations` (`security: [{csrfToken: []}]`, `x-required-role: PUBLIC`): **`9`** operations (`login`, `register`, `forgot-password`, `reset-password`, `dangnhap/dang-nhap` x 4, `practice/start`).
  - `Authenticated GET` (`security: [{sessionAuth: []}]`): **`8`** operations (`/api/auth/me`, `/api/auth/profile`, `/api/history*` x 3, `/api/*/draft` x 2, `/api/media/recordings/{fileName}` [`OWNER_OR_ADMIN`]).
  - `Authenticated Mutations` (`security: [{sessionAuth: [], csrfToken: []}]`, `x-required-role: AUTHENTICATED`): **`14`** operations (`logout`, `PUT /api/auth/profile`, `change-password`, `exam/submit` & `nopbai` aliases, `speaking/upload-recording` x 2, `writing/save-draft` x 2, `PUT /*/draft` x 2, `POST /api/history`).
  - `Admin GET` (`security: [{sessionAuth: []}]`, `x-required-role: ADMIN`): **`23`** operations (`/api/users*` x 2, `/api/admin/**` GETs).
  - `Admin Mutations` (`security: [{sessionAuth: [], csrfToken: []}]`, `x-required-role: ADMIN`): **`34`** operations (`PATCH /api/users/{id}/status`, toàn bộ POST/PUT/PATCH/DELETE `/api/admin/**`, `/api/questions/**`, `/api/exams/**`).
- **Giới hạn ghi nhận ở source Java (`DOC-001`):** `backend/src/main/java/com/nhom5/toeicbackend/config/OpenApiConfig.java` (dòng `20–26`) chưa khai báo `Components.securitySchemes` nên endpoint runtime `/v3/api-docs` (hoặc chạy Maven với `-DsyncOpenApiDocs=true`) sẽ chưa tự phát sinh `securitySchemes`. Hiện `backend/pom.xml` đặt `<syncOpenApiDocs>false</syncOpenApiDocs>` nên `mvnw clean test` không ghi đè file tĩnh đã bổ sung; đề xuất cập nhật `OpenApiConfig.java` ở WP kỹ thuật riêng.

---

## E. QA Test Case Verification (`docs/qa/QA_TEST_CASES.md`)

- **Kiểm đếm & Tính toàn vẹn (xác minh bằng script parse trực tiếp):**
  - Tổng số Test Cases: **`52`** (Master Tracker: **`52`** dòng, Detail Specs: **`52`** mục, số ID duy nhất: **`52`**, khớp 1:1 giữa bảng tổng hợp và phần chi tiết, `0` ID trùng lặp).
  - Phân loại theo **Priority:** `Critical: 26` · `High: 20` · `Medium: 5` · `Low: 1` (`Critical + High = 46`).
  - Phân loại theo **Requirement Tier:** **`50` Bắt buộc (`Có`)** [`26` Critical + `20` High + `4` Medium: `TC-STU-12`, `TC-UI-05`, `TC-UI-06`, `TC-UI-08`] · **`1` Điều kiện (`Khi có SMTP`: `TC-AUTH-10`, Medium)** · **`1` Khuyến nghị (`Khuyến nghị`: `TC-UI-07`, Low)**.
  - Trạng thái hiện tại: **`52 / 52 NOT RUN`** ở cả Master Tracker lẫn Detail section (`0` case tự đánh dấu `PASS`/`FAIL`).
- **Các test case đã chuẩn hóa khớp implementation & QA DB:**
  - `TC-AUTH-08`: sửa HTTP error mong đợi khi sai mật khẩu cũ thành **`HTTP 400`** khớp `AuthController.changePassword` (`AuthController.java:219`).
  - `TC-STU-09`: tách rõ 3 phần kiểm tra — **A** (Frontend `submittingRef` + nút `disabled` chống click đúp), **B** (Backend `submissionId` idempotency trả `"duplicateIgnored": true` + cùng `resultId` + truy vấn `SELECT` xác nhận duy nhất 1 dòng trên `toeic_web_qa.exam_results`), và **C** (`autoSubmit=true` hết giờ).
  - `TC-SEC-02`: đồng bộ tên request `0.1`, `0.2`, `0.3` theo Postman Collection mới.
  - `TC-SEC-04`: bổ sung kiểm thử `PUT /api/auth/profile` không nhận giả mạo `userId` từ body.
  - `TC-SEC-06`: đính chính chặn path traversal `/api/media/files/..` được xử lý bởi Spring HttpFirewall / `MediaController` (`HTTP 400/404`), không phải `AdminInterceptor`.
  - `TC-SEC-10`: gắn đúng scope Smoke Test (`29` requests) chạy duy nhất trên `toeic_web_qa`.
- **Exit Criteria thống nhất across 4 docs:** Phải đạt **`50/50` case `Bắt buộc: Có`**, thực hiện `TC-AUTH-10` nếu có SMTP thật, ghi nhận trạng thái `TC-UI-07`, `0` lỗi Critical/High mở, có log `BUG-Txx` & Retest cho mọi lỗi, xác minh PostgreSQL 18 `toeic_web_qa` + bảo toàn `GOTOEIC_MOCK_TEST_01`, và chỉ ký `RELEASE_CHECKLIST.md` dựa trên bằng chứng thực tế trong `QA_TEST_EVIDENCE.md`.

---

## F. Database QA Preparation (`toeic_web_qa`)

1. **Quy tắc phân tách bắt buộc:** `toeic_web_db` (Dev) tuyệt đối không dùng cho thao tác ghi QA; mọi test thủ công và Postman Smoke Test phải dùng **`toeic_web_qa`**.
2. **Cách tạo & khôi phục an toàn (từ backup hợp lệ):**
   ```powershell
   $timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
   New-Item -ItemType Directory -Force -Path .\backups | Out-Null
   pg_dump -h localhost -p 5432 -U postgres -d toeic_web_db -F p -f ".\backups\source_for_qa_$timestamp.sql"
   createdb -h localhost -p 5432 -U postgres toeic_web_qa
   $env:PGCLIENTENCODING = "UTF8"
   psql -h localhost -p 5432 -U postgres -d toeic_web_qa -v ON_ERROR_STOP=1 -f ".\backups\source_for_qa_$timestamp.sql"
   ```
   *(Nếu tạo `toeic_web_qa` mới trống chưa có dữ liệu: chạy lần lượt `database\schema\gotoeic.sql` -> `database\seed\Data_TOEIC_Mau.sql` -> `database\seed\MockTest01_Full4Skills.sql`.)*
3. **Cấu hình Backend trỏ QA (`application.properties.example` mặc định fallback là `toeic_web_db`, nên BẮT BUỘC gán `$env:DB_URL`):**
   ```powershell
   $env:DB_URL = "jdbc:postgresql://localhost:5432/toeic_web_qa"
   $env:DB_USERNAME = "<QA_DATABASE_USER>"
   $env:DB_PASSWORD = "<QA_DATABASE_PASSWORD>"
   $env:APP_ENV = "dev"
   ```
4. **Cách xác minh trước khi test:** Kiểm tra `Write-Host $env:DB_URL` trong chính terminal khởi chạy Backend và truy vấn `pg_stat_activity` (`SELECT datname, usename FROM pg_stat_activity WHERE datname IN ('toeic_web_db', 'toeic_web_qa') AND state IS NOT NULL;`) để khẳng định JDBC chỉ kết nối `toeic_web_qa`.
5. **Thao tác bị cấm:** Không kết nối QA tool/Postman vào `toeic_web_db`; không `DROP`/`TRUNCATE`/`DELETE` toàn bảng; không sửa/ẩn/xóa `GOTOEIC_MOCK_TEST_01`; không chạy `scripts/wp3_remediate_postgres.sql` trong quá trình cài đặt/QA.

---

## G. Build & Verification Results (Sau chỉnh sửa tài liệu & API Specs WP-8.1)

| Hạng mục kiểm tra | Lệnh / Công cụ thực thi thực tế | Kết quả quan sát |
|---|---|---|
| **Postman Collection Validation** | Node `v24.14.0` parse `docs/api/GoToeic.postman_collection.json` | **PASS** — JSON hợp lệ, schema `v2.1.0`, `29` requests, `10` biến (0 missing vars), `hasHardcodedPractice = false`, `0` query `userId=` trong URL |
| **OpenAPI 3.1.0 Validation** | Node `v24.14.0` parse `docs/api/openapi.json` | **PASS** — JSON hợp lệ, `OpenAPI 3.1.0`, `v2.0.0`, `78` paths, `100` operations, đủ `sessionAuth` & `csrfToken`, `0` scheme reference lỗi |
| **QA Test Cases Integrity & Hygiene** | Node parser trên `docs/qa/QA_TEST_CASES.md` + quét secret/abs-path | **PASS** — `52/52` unique IDs (`26` Critical, `20` High, `5` Medium, `1` Low; `50` Mandatory, `1` Conditional, `1` Recommended), **`52/52 NOT RUN`**, `0` secret lộ trong `.env.example`/Postman/Guides |
| **Relative Markdown Links Check** | Node link checker trên toàn bộ `14` tệp `.md` (gồm `README.md`, `docs/`) | **PASS (`0` broken links sau khi tạo báo cáo hiện tại)** *(xác minh lại ngay bên dưới)* |
| **Frontend Vite Production Build** | `Set-Location frontend; npm run build` | **PASS (`4.13 s`, exit `0`)** — trên Node `v24.14.0` / `npm 11.21.0`: `1620` modules -> `../backend/src/main/resources/static/`, main JS bundle `265.71 kB` (`80.31 kB` gzip), `0` cảnh báo `> 500 kB` |
| **Backend Maven + JUnit Suite (H2)** | `Set-Location backend; .\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"` | **PASS (`BUILD SUCCESS`, `01:11 min`)** — biên dịch `82` main & `23` test `.java` files, **`Tests run: 100, Failures: 0, Errors: 0, Skipped: 0`** (xác minh `SwaggerDocTest` không bị hỏng sau khi cập nhật `openapi.json`). *(Dùng cờ `-o` và `aether.syncContext.named.factory=noop` do sandbox không nối Internet.)* |
| **Frontend Fresh `npm ci` (Network)** | *(Chưa chạy lại `npm ci` vì sandbox không có kết nối npm registry)* | **`NOT VERIFIED`** trong sandbox; cây phụ thuộc `npm ls --depth=0` đã xác minh khớp `package-lock.json` |
| **PostgreSQL 18 Live & Chrome/Edge Manual QA** | *(Bị cấm ghi DB dev và thuộc phần Tester thủ công)* | **`NOT RUN` / `NOT VERIFIED`** (`52/52` case giữ `NOT RUN`) |
| **Gmail SMTP Real Send (`TC-AUTH-10`)** | *(Chỉ mới test qua mock/spy `JavaMailSender` ở `Wp4bSmtpIntegrationTest`)* | **`NOT VERIFIED`** với tài khoản Gmail SMTP thật |

---

## H. Remaining Issues & Gaps

| Hạng mục / Lỗi / Khoảng trống | File / Vị trí liên quan | Ảnh hưởng & Tình trạng thực tế | Hướng đề xuất |
|---|---|---|---|
| **WP-5 Personal Stats & Top 10 Leaderboard chưa triển khai BE** | [ProgressPage.jsx](../../frontend/src/pages/ProgressPage.jsx#L56-L60) (thiếu `/api/stats/users/{id}`, `/api/leaderboard`) | `NOT IMPLEMENTED`: `ProgressPage` đã tổng hợp trung thực từ `/api/history` và hiển thị `PendingApiBanner`. Không tự ý thêm endpoint trong WP-8.1. | Nghiệm thu theo phạm vi đã điều chỉnh hoặc tách WP riêng nếu giảng viên yêu cầu thêm. |
| **`OpenApiConfig.java` chưa phát sinh động `securitySchemes`** | [OpenApiConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/OpenApiConfig.java#L20-L27) | `DOC-001`: Nếu sau này chạy Maven với `-DsyncOpenApiDocs=true`, `openapi.json` sẽ bị ghi đè mất `sessionAuth` và `csrfToken`. | Đề xuất 1 WP nhỏ cập nhật `OpenApiConfig.java` thêm `.components(new Components().addSecuritySchemes(...))`. |
| **Cookie `Secure=true` & HTTPS Production chưa cấu hình** | [application.properties.example](../../backend/src/main/resources/application.properties.example#L14-L16), [AuthController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java#L122-L127) | `ENV-004` (`NOT IMPLEMENTED` / `NOT VERIFIED`): Phù hợp chạy HTTP localhost dev/QA, nhưng **không đủ an toàn cho Production công khai qua Internet**. | Bắt buộc bật TLS + `server.servlet.session.cookie.secure=true` trước khi deploy Production. |
| **Gmail SMTP gửi thư thật chưa test end-to-end** | [PasswordResetDeliveryService.java](../../backend/src/main/java/com/nhom5/toeicbackend/service/PasswordResetDeliveryService.java) | Mới `VERIFIED` qua Mock/Spy (`Wp4bSmtpIntegrationTest`), chưa test với tài khoản Gmail App Password thật. | Tester thực hiện `TC-AUTH-10` nếu được cấp biến `MAIL_*` thật; nếu không thì ghi `BLOCKED` / `NOT RUN`. |
| **PostgreSQL 18 QA & Chrome/Edge Manual QA chưa chạy** | [QA_TEST_CASES.md](QA_TEST_CASES.md) (`52/52 NOT RUN`) | Các test JUnit hiện tại chạy trên H2 `MODE=PostgreSQL`, chưa kiểm chứng trên giao diện trình duyệt thật + PostgreSQL 18 live. | Giao Tester thực hiện đầy đủ theo Checklist Mục I dưới đây trên `toeic_web_qa`. |

---

## I. Tester Handoff Checklist (Các bước Tester Thực hiện Tiếp theo)

1. **[ ] Kiểm tra máy Windows 11:** `java -version` (JDK 21), `node -v` (khuyến nghị Node 24 LTS; đã xác minh `v24.14.0`), `psql --version` (PostgreSQL 18), Chrome & Edge bản mới nhất.
2. **[ ] Clone & cấu hình local:** `Copy-Item backend\src\main\resources\application.properties.example backend\src\main\resources\application.properties` (không commit secret lên Git).
3. **[ ] Tạo DB QA riêng `toeic_web_qa`:** Chụp backup nguồn sạch (`pg_dump` read-only) -> `createdb ... toeic_web_qa` -> restore bằng `psql` (hoặc chạy 3 script `schema -> Data_TOEIC_Mau -> MockTest01_Full4Skills` nếu DB QA trống hoàn toàn). Verify có `16` bảng và `GOTOEIC_MOCK_TEST_01` đủ `219` câu / `42` stimuli / `4` sections.
4. **[ ] Xác minh biến môi trường QA trước khi chạy Backend:** Đặt `$env:DB_URL="jdbc:postgresql://localhost:5432/toeic_web_qa"`, `$env:DB_USERNAME`, `$env:DB_PASSWORD`, kiểm tra `pg_stat_activity` bảo đảm **KHÔNG** nối vào `toeic_web_db`.
5. **[ ] Build & Chạy:** Từ root chạy `Set-Location frontend; npm ci; npm run build`, sau đó mở Backend từ root (`Set-Location ..\backend; .\mvnw.cmd spring-boot:run`) và mở `http://localhost:8080`.
6. **[ ] Thực thi `50` Test Case Bắt buộc (+ `TC-AUTH-10` nếu có SMTP & `TC-UI-07` Khuyến nghị):** Ghi Actual Result, Status, ngày chạy, ảnh chụp (đã che cookie/mật khẩu/token) vào [`QA_TEST_CASES.md`](QA_TEST_CASES.md) & [`QA_TEST_EVIDENCE.md`](QA_TEST_EVIDENCE.md). Không sửa/xóa `GOTOEIC_MOCK_TEST_01`; dữ liệu tạo mới đặt tiền tố `QA_`.
7. **[ ] Chạy Postman Smoke Test (`TC-SEC-10`):** Import [`GoToeic.postman_collection.json`](../api/GoToeic.postman_collection.json), điền biến QA cục bộ (`studentEmail`, `studentPassword`, `adminEmail`, `adminPassword`), bật Cookie Jar, chạy tuần tự `Folder 0 -> 1 -> 2 -> 3` trên `toeic_web_qa`.
8. **[ ] Log Defect & Sign-Off:** Mọi lỗi phát hiện ghi thành `BUG-Txx` vào [`QA_DEFECT_LOG.md`](QA_DEFECT_LOG.md); sau khi sửa phải có kết quả **Retest**, kiểm tra bảo toàn `GOTOEIC_MOCK_TEST_01`, rồi mới trình Chủ dự án phê duyệt [`RELEASE_CHECKLIST.md`](../deployment/RELEASE_CHECKLIST.md).

---

## J. Final Status

- **Hồ sơ Bàn giao QA (WP-8.1):** **`READY FOR TESTER HANDOFF`**
- **Trạng thái Phát hành Hệ thống:** **`NOT READY FOR PRODUCTION`** *(chưa thực hiện 52 test case thủ công Chrome/Edge trên `toeic_web_qa`, chưa test Gmail SMTP thực tế và chưa cấu hình Production HTTPS + Cookie `Secure=true`).*
