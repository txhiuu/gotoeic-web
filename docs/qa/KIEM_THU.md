# TÀI LIỆU KIỂM THỬ HỆ THỐNG – GOTOEIC (CẬP NHẬT WP-8)

> Tài liệu tổng hợp cấu trúc kiểm thử tự động hiện hành của Backend/Frontend và liên kết tới bộ hồ sơ kiểm thử thủ công WP-8 bàn giao cho **QA Tester**.

---

## 1. Kiểm thử Tự động (Automated Testing)

### 1.1 Backend JUnit 5 + MockMvc (CSDL cô lập H2 `MODE=PostgreSQL`)
Từ thư mục gốc repository:
```powershell
cd backend
.\mvnw.cmd clean test
```
*Lưu ý:* `backend/pom.xml` đã cấu hình sẵn `maven-surefire-plugin` với `-javaagent` cho `byte-buddy-agent` trên Java 21. Bộ test sử dụng H2 in-memory (`backend/src/test/resources/schema.sql`, `data.sql`) cùng script trong `database/`, hoàn toàn cô lập khỏi PostgreSQL 18 live.

Các nhóm test chính hiện có (`22` class kiểm thử):
- **Baseline & Luồng cơ bản:** `BackendTest`, `LoginTest`, `DangNhapTest`, `NopBaiTest`, `NopBaiApiTest`, `LuongNghiepVuTest`, `AdminCrudTest`, `ExamResultControllerTest`, `SwaggerDocTest`, `ToeicBackendApplicationTests`.
- **WP-1 SPA & Redirect:** `SpaRoutingTest` (SPA routes & redirect `/admin.html` -> `/admin`).
- **WP-2 Security & Submission:** `Wp2SecurityAndExamTest` (chống brute-force `429`, che `correctAnswer`, RBAC, IDOR, `autoSubmit`, `submissionId`).
- **WP-3 Database & Dataset:** `Wp3DatabaseAndDatasetTest` (schema 4 kỹ năng, ràng buộc dữ liệu & idempotency).
- **WP-4 Account, CSRF & SMTP:** `Wp4AccountProfileTest`, `Wp4aCsrfSecurityTest` (Synchronizer CSRF Token), `Wp4bSmtpIntegrationTest` (mock `JavaMailSender`, anti-enumeration, không log secret).
- **Mock Test 01 (Full 4 Skills):** `MockTest01Full4SkillsTest` (219 câu, 42 stimuli, 73 media, thu âm Speaking, lưu nháp Writing, bảo vệ đề chuẩn).
- **WP-6 Admin Console:** `Wp61AdminDashboardAuthTest`, `Wp62UserManagementTest`, `Wp63QuestionBankManagementTest`, `Wp64ExamManagementTest`.
- **WP-7 Analytics & Import/Export:** `Wp7AnalyticsImportExportTest` (Analytics tách hệ điểm, Import `.xlsx` 2 bước + rollback, Export `.xlsx`/`.csv` UTF-8 BOM & chống Formula Injection).

### 1.2 Frontend Production Build (Vite)
Từ thư mục gốc repository:
```powershell
cd frontend
npm run build
```
Kiểm tra: exit code `0`, `React.lazy` tách chunk theo route, xuất bundle sạch vào `backend/src/main/resources/static/`.

---

## 2. Tài liệu Kiểm thử Thủ công (Manual QA Package cho Tester)

Toàn bộ kịch bản test thủ công trên Google Chrome, Microsoft Edge, Responsive Viewports, PostgreSQL 18 QA (`toeic_web_qa` — **tách riêng khỏi** `toeic_web_db`) và Postman Smoke Test được tổ chức tại `docs/qa/`:
1. **[Kế hoạch Kiểm thử & Hướng dẫn Handoff (QA_TEST_PLAN.md)](QA_TEST_PLAN.md)** — Quy trình từng bước thiết lập `toeic_web_qa`, quy tắc bảo toàn `GOTOEIC_MOCK_TEST_01`, phân ranh 8 tiêu chí Exit Criteria.
2. **[Bộ Test Case Chi tiết (QA_TEST_CASES.md)](QA_TEST_CASES.md)** — `52` test case chi tiết (`50` Bắt buộc [`26` Critical, `20` High, `4` Medium] + `1` Điều kiện SMTP `TC-AUTH-10` + `1` Khuyến nghị `TC-UI-07`), trạng thái hiện tại `52/52 NOT RUN`.
3. **[Nhật ký Lỗi & Audit Findings (QA_DEFECT_LOG.md)](QA_DEFECT_LOG.md)** — Defect log xác nhận, giới hạn môi trường (`ENV-001..004`, `DOC-001`) và mẫu ghi nhận lỗi cho Tester.
4. **[Bằng chứng Kiểm thử & Phiếu Ký Duyệt (QA_TEST_EVIDENCE.md)](QA_TEST_EVIDENCE.md)** — Nơi lưu kết quả thực thi, xác minh kết nối `toeic_web_qa`, ảnh chụp màn hình và chữ ký xác nhận.
5. **[Hướng dẫn Triển khai & Backup (DEPLOYMENT_GUIDE.md)](../deployment/DEPLOYMENT_GUIDE.md)** & **[Release Checklist (RELEASE_CHECKLIST.md)](../deployment/RELEASE_CHECKLIST.md)**.
6. **[Báo cáo Xác minh Handoff WP-8.1 (QA_HANDOFF_VERIFICATION_REPORT.md)](QA_HANDOFF_VERIFICATION_REPORT.md)** — Tổng hợp kết quả rà soát trước bàn giao QA Tester.

---

## 3. Sử dụng API Docs & Postman Collection
- **Swagger UI (khi Backend chạy):** `http://localhost:8080/swagger-ui.html`
- **OpenAPI Spec tĩnh:** [`docs/api/openapi.json`](../api/openapi.json) (`OpenAPI 3.1.0`, `78` paths, `100` operations, đã khai báo `sessionAuth` cookie `JSESSIONID` & `csrfToken` header `X-CSRF-TOKEN`).
- **Postman Collection (API Smoke Test):** [`docs/api/GoToeic.postman_collection.json`](../api/GoToeic.postman_collection.json)
  - Gồm `29` request Smoke Test tiêu biểu (Auth/CSRF, Profile, Public Exams, Practice, Submit Practice + Idempotency, History via `HttpSession`, Admin Read/Analytics/Export); **không** thay thế toàn bộ 100 OpenAPI operations hoặc 52 test case UI.
  - Bắt buộc chạy trên **`toeic_web_qa`** (không chạy lên `toeic_web_db`) và tự điền biến mật khẩu QA >= 8 ký tự trước khi chạy.
