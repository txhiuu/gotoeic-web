# BÁO CÁO NGHIỆM THU WORK PACKAGE C (WP-C) – SESSION AUTHENTICATION, AUTHORIZATION & IDOR

- **Dự án:** GoToeic – Website ôn luyện TOEIC 4 kỹ năng (`Client–Server`)
- **Phạm vi thực hiện:** Chỉ **WP-C** (căn cứ [`docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md) và kết quả WP-B)
- **Trạng thái:** **HOÀN TẤT IMPLEMENTATION & KIỂM THỬ TỰ ĐỘNG – CHỜ NGHIỆM THU TRƯỚC KHI QUA WP-E**

---

## 1. Tóm tắt Mục tiêu WP-C

1. Kiểm tra trạng thái `users.is_active` và `users.role` trực tiếp từ Database trên mọi request cần xác thực / phân quyền thay vì tin vào thuộc tính lưu tĩnh trong `HttpSession`.
2. Gia cố `AdminInterceptor`, `AuthSessionHelper` và các Controller để thu hồi (`invalidate`) ngay `HttpSession` cũ khi tài khoản bị khóa (`is_active = FALSE`), bị xóa, hoặc bị thay đổi quyền (`role` thay đổi, vd. `ADMIN -> STUDENT` hay `STUDENT -> ADMIN`).
3. Rà soát và khóa toàn bộ lỗ hổng IDOR trên **History**, **Exam Results**, **Exam Drafts**, **Speaking Submissions**, **Writing Submissions**, **Recording Media**, và **Profile**.
4. Loại bỏ việc Frontend gửi `userId` lên các API lịch sử và nộp bài; máy chủ chỉ xác định chủ sở hữu từ phiên đăng nhập đã đối chiếu Database.
5. Giữ nguyên `HttpSession`, `BCrypt`, `CSRF`, `JdbcTemplate`, cấu trúc Database và không chạm phạm vi WP-D, WP-E, WP-E2, WP-F, WP-G.

---

## 2. Các File Đã Kiểm Tra

- **Config & Session Security:**
  - `backend/src/main/java/com/nhom5/toeicbackend/config/AdminInterceptor.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/config/AuthSessionHelper.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/config/CsrfInterceptor.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java`
- **Controllers, Services & DAOs:**
  - `AuthController.java`, `DangNhapController.java`, `UserController.java`, `ExamResultController.java`, `NopBaiController.java`, `SpeakingWritingController.java`, `MediaController.java`, `QuestionController.java`, `ExamController.java`, `PracticeController.java`
  - `AdminAnalyticsController.java`, `AdminContentController.java`, `AdminExamController.java`, `AdminImportExportController.java`, `AdminMediaController.java`, `CategoryAdminController.java`, `StimulusController.java`, `ThongKeController.java`
  - `DangNhapServiceImpl.java`, `NopBaiServiceImpl.java`, `SpeakingSubmissionDAOImpl.java`, `WritingSubmissionDAOImpl.java`, `ExamDraftDAOImpl.java`
- **Frontend:**
  - `frontend/vite.config.js`, `frontend/package.json`
  - `frontend/src/api/client.js`, `frontend/src/api/index.js`
  - `frontend/src/pages/HistoryPage.jsx`, `frontend/src/pages/ProgressPage.jsx`, `frontend/src/pages/ExamRoomPage.jsx`, `frontend/src/pages/ExamResultPage.jsx`
- **Tests & Docs:**
  - `backend/src/test/resources/schema.sql`, `Wp61AdminDashboardAuthTest.java`, `Wp62UserManagementTest.java`, `Wp4AccountProfileTest.java`, `Wp4aCsrfSecurityTest.java`, `Wp2SecurityAndExamTest.java`, `MockTest01Full4SkillsTest.java`, `BackendTest.java`, `AdminCrudTest.java`, `DangNhapTest.java`, `NopBaiTest.java`
  - `docs/api/GoToeic.postman_collection.json`, `docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md`

---

## 3. Các File Đã Sửa / Tạo

| Thao tác | File | Mô tả thay đổi |
|---|---|---|
| **Tạo** | `backend/src/main/java/com/nhom5/toeicbackend/service/SessionAuthService.java` | Lớp xác thực Session tập trung gắn DB (`userDAO.findById`): kiểm tra `is_active` và đối chiếu `users.role` với session; tự thu hồi/invalidate session cũ ngay khi bị khóa, thiếu user, hoặc thay đổi quyền. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/config/AdminInterceptor.java` | Inject `SessionAuthService`; kiểm tra DB `is_active` và `role = ADMIN` trên mọi request quản trị; trả `401` + invalidate nếu tài khoản bị khóa, trả `403` + invalidate nếu thay đổi quyền; giữ `403` mà không hủy session hợp lệ của Student bình thường. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java` | Truyền `SessionAuthService` vào `new AdminInterceptor(sessionAuthService)` trong `addInterceptors`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/config/AuthSessionHelper.java` | `AuthSessionHelper.isAdmin(request)` tra `SessionAuthService` từ `WebApplicationContext` thay vì đọc `userRole` tĩnh từ `HttpSession`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java` | `/me`, `/profile`, `/change-password` dùng `SessionAuthService`; chặn `userId`/`id` mạo danh khác chủ phiên với `403` trên `/profile` (GET/PUT) và `/change-password`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/UserController.java` | Ủy quyền `resolveAuthenticatedAdmin(request)` cho `SessionAuthService.resolveActiveAdmin(request)`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/QuestionController.java` | `getAll` và `getById` kiểm tra quyền Admin theo DB thông qua `SessionAuthService.isAdmin(request)`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/MediaController.java` | `/api/media/recordings/{fileName}` kiểm tra `requireActiveUser(request)` từ DB (khóa/đổi quyền -> `401` + invalidate) và chỉ cho phép chính chủ hoặc Admin đang hoạt động (`403` nếu khác chủ). |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java` | `GET /api/history`, `/{id}`, `/{id}/details` dùng `SessionAuthService.resolveActiveSessionUserId(request)`; luôn truy vấn theo ID phiên đã kiểm tra DB và chặn `userId` param mạo danh (`403`). |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java` | Dùng `SessionAuthService`; chặn mọi `userId` mạo danh (kể cả không phải số -> `403`); bổ sung `validateSpeakingOwnership` chặn học viên gắn `/api/media/recordings/...` của học viên khác hoặc khác đề vào `speakingResponses` (`403`/`400`). |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/SpeakingWritingController.java` | Toàn bộ 4 API (`/speaking/upload-recording`, `/writing/save-draft`, `GET/PUT /{examId}/draft`) dùng `SessionAuthService` (invalidate session nếu bị khóa/đổi quyền -> `401`), chặn `userId` mạo danh (`403`), và `getDraft` xác minh đề thi công khai (`404` nếu đề ẩn). |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/AdminExamController.java`<br>`AdminMediaController.java`<br>`AdminImportExportController.java` | Lấy ID Admin thao tác qua `SessionAuthService.resolveActiveSessionUserId(request)`. |
| **Sửa** | `frontend/src/api/index.js`<br>`frontend/src/pages/HistoryPage.jsx`<br>`frontend/src/pages/ProgressPage.jsx`<br>`frontend/src/pages/ExamRoomPage.jsx` | Gỡ tham số `userId` khỏi `historyApi` (`getMine`, `getByUserId`) và `examApi.submit` / `ExamRoomPage.jsx`; đồng bộ build React vào `backend/src/main/resources/static/`. |
| **Tạo** | `backend/src/test/java/com/nhom5/toeicbackend/WpCSessionAndIdorTest.java` | Bổ sung 5 test tích hợp `WPC-01` -> `WPC-05` xác minh cả HTTP response, `session.isInvalid()`, và trạng thái Database. |
| **Tạo** | `docs/reports/WP_C_REPORT.md` | Báo cáo nghiệm thu WP-C này. |

*(Không chỉnh sửa Database schema hay dữ liệu `toeic_web_db`/`toeic_web_qa`; vẫn giữ nguyên toàn bộ 151 tệp media tĩnh trong `static/media/`.)*

---

## 4. Kết Quả Kiểm Thử Thực Tế (Sau Edit Cuối Cùng)

### 4.1. Build Frontend
```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\frontend
npm run build
```
- **Kết quả:** Exit code `0`, `vite v6.4.6` transformed **1,623 modules**, xuất thành công vào `backend/src/main/resources/static/` trong `40.67s`; giữ nguyên toàn bộ **151** file trong `static/media/`.

### 4.2. Backend Clean JUnit Suite
```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\backend
.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"
```
- **Kết quả:** **`BUILD SUCCESS`** (`Total time: 01:17 min`), biên dịch sạch `83` main files + `26` test files (`Java 21`, Spring Boot `4.1.2`, H2 `MODE=PostgreSQL`).
- **Tổng số JUnit tests:** **`112` tests run · `0` failures · `0` errors · `0` skipped** trên **25 test classes**:
  - `AdminCrudTest`: 3/3 PASS
  - `BackendTest`: 10/10 PASS
  - `DangNhapTest`: 3/3 PASS
  - `ExamResultControllerTest`: 5/5 PASS
  - `LoginTest`: 2/2 PASS
  - `LuongNghiepVuTest`: 3/3 PASS
  - `MockTest01Full4SkillsTest`: 5/5 PASS
  - `MockTestExpansionSplitTest`: 2/2 PASS
  - `NopBaiApiTest`: 3/3 PASS
  - `NopBaiTest`: 2/2 PASS
  - `SpaRoutingTest`: 2/2 PASS
  - `SwaggerDocTest`: 1/1 PASS
  - `ToeicBackendApplicationTests`: 4/4 PASS
  - `Wp2SecurityAndExamTest`: 9/9 PASS
  - `Wp3DatabaseAndDatasetTest`: 6/6 PASS
  - `Wp4AccountProfileTest`: 6/6 PASS
  - `Wp4aCsrfSecurityTest`: 6/6 PASS
  - `Wp4bSmtpIntegrationTest`: 5/5 PASS
  - `Wp61AdminDashboardAuthTest`: 5/5 PASS
  - `Wp62UserManagementTest`: 5/5 PASS
  - `Wp63QuestionBankManagementTest`: 4/4 PASS
  - `Wp64ExamManagementTest`: 3/3 PASS
  - `Wp7AnalyticsImportExportTest`: 8/8 PASS
  - `WpBSecureSubmissionTest`: 5/5 PASS
  - `WpCSessionAndIdorTest`: 5/5 PASS *(mới: `WPC-01` -> `WPC-05`)*

### 4.3. Kịch bản Kiểm thử Bảo mật WP-C (`WpCSessionAndIdorTest`)
1. **`WPC-01` (Locked Student):** Khóa `is_active = FALSE` trong DB (`users`) khi Student giữ nhiều `HttpSession` cũ -> `/api/auth/me`, `/api/auth/profile`, `/api/history`, `/api/history/{id}/details`, `/api/exam/1/draft`, `POST /api/exam/submit` đều trả **`401 Unauthorized`**, `session.isInvalid() == true`, số dòng `exam_results` không đổi, và đăng nhập lại bị từ chối `401`.
2. **`WPC-02` (Locked Admin):** Khóa `is_active = FALSE` trong DB của Admin -> `/api/admin/statistics` trả **`401 Unauthorized`**, `POST /api/exams` trả **`401`**, `session.isInvalid() == true`, số dòng `exams` không tăng, `/api/users` trả `403`, và `GET /api/questions/1` chuyển về Learner DTO ẩn `correctAnswer` đồng thời invalidate session cũ.
3. **`WPC-03` (Demoted & Role-Changed Sessions):**
   - Admin bị hạ xuống `STUDENT` trong DB: `GET /api/admin/statistics` trả **`403`**, `session.isInvalid() == true`, `/api/auth/me` sau đó trả `401`; session khác gọi `GET /api/questions/1` không lộ `correctAnswer` và bị invalidate.
   - Student được nâng lên `ADMIN` trong DB: session `STUDENT` cũ gọi `/api/admin/statistics` vẫn bị **`403`** và invalidate (buộc đăng nhập lại để nhận quyền mới).
   - Student hợp lệ gọi `/api/admin/statistics` bị **`403`** nhưng `session.isInvalid() == false` (vẫn gọi `GET /api/history` `200`).
4. **`WPC-04` (Cross-Student IDOR – History, Exam Results & Profile):** Student B cố đọc/ghi với ID hoặc `resultId` của Student A trên `GET /api/history?userId=`, `/api/history/{id}`, `/api/history/{id}/details`, `POST /api/exam/submit`, `GET/PUT /api/auth/profile`, `POST /api/auth/change-password` -> toàn bộ bị từ chối **`403 Forbidden`**; xác minh DB `exam_results`, `users.full_name`, và `users.password` của Student A giữ nguyên hoàn toàn.
5. **`WPC-05` (Cross-Student IDOR – Drafts, Writing, Speaking & Recording Media):** Student B cố đọc/ghi `exam_drafts` (`GET/PUT /api/exam/{id}/draft`), ghi đè `writing_submissions` (`/api/exam/writing/save-draft`), upload Speaking hộ (`/api/exam/speaking/upload-recording`), gắn `audioUrl` `/api/media/recordings/...` của Student A vào `POST /api/exam/submit` -> toàn bộ bị chặn **`403 Forbidden`** và DB `exam_drafts`, `writing_submissions`, `speaking_submissions`, `exam_results` không bị sai lệch. Trên `/api/media/recordings/{fileName}`: Guest `401`, Student B `403`, Admin đang hoạt động `200`, Admin hạ quyền `401` + invalidate, Student A bị khóa `401` + invalidate.

---

## 5. Ảnh Hưởng Tới Chức Năng Cũ & Vấn Đề Còn Tồn Tại

### 5.1. Tương thích luồng hiện tại
- Toàn bộ chức năng Guest, Student (làm bài 4 kỹ năng, Practice, lưu Draft, upload Speaking, lưu Writing, nộp bài, xem History/Details, đổi mật khẩu, cập nhật Profile) và Admin (Dashboard, Users, Questions, Stimuli/Media, Exams, Import/Export) tiếp tục hoạt động bình thường với `112/112` test JUnit xanh.
- Đã kiểm tra `DangNhapController` (`DangNhapTest`) và `NopBaiService` (`NopBaiTest`) vẫn giữ chữ ký tương thích ngược.

### 5.2. Vấn đề còn lại (thuộc các Work Package sau)
- **WP-E (Exam Question Scope & Grading):** Khóa phạm vi câu hỏi trong `NopBaiServiceImpl.filterTargetQuestions` cho chế độ `FULL_TEST` so với `PRACTICE`.
- **WP-D (Typed DTO & Leak Prevention):** Tách DTO tĩnh cho Learner/Review/Admin, lọc câu hỏi chỉ thuộc đề ẩn (`is_public = FALSE`) ở `QuestionController`/`PracticeController`, và kiểm tra `status = SUBMITTED` tại `ExamResultController.buildHistoryDetailResponse`.
- **WP-E2 / WP-F / WP-G:** Xây dựng `/api/stats/me` & `/api/leaderboard`, cấu hình Production (`application-prod.properties`, cookie `Secure`, health endpoint), và regression trên `toeic_web_qa` / trình duyệt.
