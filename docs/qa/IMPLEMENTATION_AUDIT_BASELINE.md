# IMPLEMENTATION AUDIT & BASELINE REPORT – GOTOEIC (WP-A)

> **Ngày kiểm tra:** 18/12/2026  
> **Phạm vi:** Rà soát chỉ đọc (`READ-ONLY`) toàn bộ mã nguồn Backend (`backend/`), Frontend (`frontend/`), Database Schema/Seed (`database/`), Surefire Test Reports, OpenAPI/Postman Specs và Scripts QA (`scripts/`).  
> **Tuân thủ WP-A:** Tuyệt đối **không sửa bất kỳ tệp source code, SQL, cấu hình hay database nào** trong gói công việc này.

---

## 1. Kiến trúc Thực tế Đã Xác minh

Đối chiếu trực tiếp từ `backend/pom.xml`, các lớp cấu hình Java, `frontend/package.json` và `frontend/src/api/`:

| Tầng | Thành phần thực tế đang dùng | Bằng chứng trong mã nguồn |
|---|---|---|
| **Backend Runtime** | Java `21`, Spring Boot `4.1.2` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jdbc`) | [`backend/pom.xml`](../../backend/pom.xml#L5-L36) |
| **Data Access** | Thuần `JdbcTemplate` (`*DAOImpl`), hoàn toàn **không** có JPA/Hibernate | [`backend/src/main/java/com/nhom5/toeicbackend/dao/`](../../backend/src/main/java/com/nhom5/toeicbackend/dao/) |
| **Database** | PostgreSQL `18` (`org.postgresql:postgresql`) cho Dev/QA; H2 In-Memory `MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE` cho JUnit | [`application.properties`](../../backend/src/main/resources/application.properties#L1-L3), [`test/application.properties`](../../backend/src/test/resources/application.properties#L3) |
| **Authentication & Session** | Stateful `HttpSession` (`JSESSIONID`, `HttpOnly=true`, `SameSite=lax`, timeout `120m`), `BCryptPasswordEncoder` (nâng cấp từ mật khẩu starter cũ khi đăng nhập), xoay session ID (`request.changeSessionId()`) khi login/đổi mật khẩu | [`AuthSessionHelper.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/AuthSessionHelper.java#L35-L65), [`UserDAOImpl.java`](../../backend/src/main/java/com/nhom5/toeicbackend/dao/UserDAOImpl.java#L51-L76), [`AuthController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java#L211-L217) |
| **CSRF & CORS** | Synchronizer Token Pattern (`SecureRandom` 32 bytes trong `HttpSession`, header `X-CSRF-TOKEN`, kiểm tra bằng `MessageDigest.isEqual`) qua Servlet Filter ưu tiên cao nhất (`Ordered.HIGHEST_PRECEDENCE + 20`) trên `/api/*`; CORS đọc từ `app.cors.allowed-origins` (`allowCredentials=true`) | [`WebConfig.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java#L32-L73), [`CsrfInterceptor.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/CsrfInterceptor.java#L27-L52) |
| **Authorization (RBAC)** | `AdminInterceptor` chặn `/api/questions/**`, `/api/exams/**`, `/api/users/**`, `/api/admin/**` (cho phép `GET` công khai `/api/questions*` và `/api/exams*`); `UserController` kiểm tra lại DB cho Admin | [`WebConfig.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java#L76-L86), [`AdminInterceptor.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/AdminInterceptor.java#L11-L42) |
| **Tiện ích BE** | `spring-boot-starter-mail` (`JavaMailSender`), Apache POI (`poi-ooxml 5.3.0`), SpringDoc OpenAPI (`3.2.0`), không dùng JWT | [`backend/pom.xml`](../../backend/pom.xml#L29-L50) |
| **Frontend** | React `^18.3.1`, Vite `^6.0.5`, React Router DOM `^6.28.0`, Tailwind CSS `^3.4.17`, `chart.js ^4.6.3`, `react-chartjs-2 ^6.0.0`, `lucide-react ^0.469.0`; build thẳng vào `backend/src/main/resources/static/` | [`frontend/package.json`](../../frontend/package.json#L11-L25), [`frontend/vite.config.js`](../../frontend/vite.config.js#L5-L19) |
| **Frontend API Client** | `fetch(..., { credentials: 'include' })`, lưu `csrfToken` thuần trong bộ nhớ (`csrfTokenMemory`, không dùng `localStorage`/URL), tự gọi `GET /api/auth/csrf` & xoay token sau login/logout/change-password, không replay POST/PUT/DELETE khi lỗi 403 CSRF | [`frontend/src/api/client.js`](../../frontend/src/api/client.js#L9-L189), [`frontend/src/api/index.js`](../../frontend/src/api/index.js#L3-L74) |

---

## 2. Các Module Đang Hoạt động

- **Backend Controllers (`19` controllers):**
  - **Auth & Tài khoản:** `AuthController`, `DangNhapController` (giữ alias tiếng Việt tương thích ngược và tạo cùng `HttpSession`), `UserController` (Admin CRUD/status).
  - **Đề thi, Câu hỏi, Luyện tập & Thi:** `ExamController`, `QuestionController`, `PracticeController`, `NopBaiController` (`/api/exam/*` & `/api/nopbai/*`), `SpeakingWritingController` (upload ghi âm Speaking, lưu nháp Writing & `exam_drafts`), `ExamResultController` (`/api/history*`), `MediaController` (stream file media & ghi âm Speaking).
  - **Quản trị (Admin):** `AdminExamController`, `AdminContentController`, `AdminMediaController`, `CategoryAdminController`, `StimulusController`, `AdminAnalyticsController`, `ThongKeController`, `AdminImportExportController`.
- **Database Schema & Dataset (`16` bảng trong [`database/schema/gotoeic.sql`](../../database/schema/gotoeic.sql)):**
  - Bảng lõi & mở rộng: `users`, `exams`, `exam_sections`, `parts`, `topics`, `levels`, `media_assets`, `stimuli`, `questions`, `exams_questions`, `exam_results`, `user_exam_details`, `login_attempts`, `speaking_submissions`, `writing_submissions`, `exam_drafts`.
  - Dataset sẵn sàng: `Data_TOEIC_Mau.sql`, `MockTest01_Full4Skills.sql`, `MockTest01_Split_LR_SW.sql`, `MockTest02_LR_SW.sql`.
- **Frontend SPA (`frontend/src/`):**
  - Public & Auth: `HomePage`, `AuthPage`, `ResetPasswordPage`, `BrandIntroOverlay`, `PublicLayout`.
  - Học viên: `ExamRoomPage`, `ExamResultPage`, `HistoryPage`, `ProgressPage`, `ProfilePage`.
  - Admin Console: `AdminLayout`, `AdminLoginPage`, `AdminDashboardPage` (Chart.js), `AdminUsersPage`, `AdminQuestionsPage`, `AdminStimulusMediaPage`, `AdminCategoriesPage`, `AdminExamsPage` (`ExamComposerModal`), `AdminSpeakingWritingPage`, `AdminImportExportPage`.

---

## 3. Những Nhận xét Của Giảng viên Đã Được Xử lý

1. **Chuyển đổi hoàn chỉnh sang React SPA + Vite + Tailwind + Client–Server:** Đã bỏ giao diện Vanilla HTML/Bootstrap cũ; tích hợp SPA routing fallback trong `WebConfig.java` (`SpaRoutingTest`).
2. **Ẩn đáp án đúng ở Backend với `QuestionDtoMapper`:** `ExamController.getById`, `NopBaiServiceImpl.layThongTinNopBai`, `PracticeController.startPractice` và `QuestionController` cho Guest/Student đều gọi `toLearnerMap` / `toSafeStimulusMap` (ẩn `correctAnswer`, `explanation`, `explanationDetail`, `transcript*`, `translationVi`, `sampleAnswer`, `rubric`, `documents[].translationVi`, nội dung/đáp án nghe Part 1–2).
3. **Bảo vệ mật khẩu & Chống Brute-force:** Dùng `BCryptPasswordEncoder` (`UserDAOImpl`), tự nâng cấp mật khẩu cũ khi đăng nhập hợp lệ; khóa tạm 5 phút sau 3 lần sai lưu bền vững trong bảng `login_attempts` (HTTP `429`), không khóa vĩnh viễn và không ảnh hưởng tài khoản khác (`Wp2SecurityAndExamTest`).
4. **CSRF Synchronizer Token & Session Fixation:** Đã triển khai `CsrfInterceptor` + Filter `/api/*`, xoay token + `request.changeSessionId()` khi login và đổi mật khẩu, `HttpOnly Cookie` (`Wp4aCsrfSecurityTest`).
5. **Chống nộp trùng bài thi (`submissionId`):** Hỗ trợ kiểm tra idempotency ở `NopBaiServiceImpl` + unique constraint/lookup `exam_results` (`Wp2SecurityAndExamTest`).
6. **Cô lập quyền sở hữu dữ liệu trên phần lớn luồng chính:**
   - `AuthController` (`/profile`, `/change-password`) đọc `userId` từ Session và kiểm tra `is_active` trong DB.
   - `SpeakingWritingController` (`uploadSpeakingRecording`, `saveWritingDraft`, `getDraft`, `saveDraft`) kiểm tra `userDAO.findById` + `is_active` và kiểm tra câu hỏi thuộc đề thi (`belongsToExam`).
   - `MediaController.streamSpeakingRecording` kiểm tra chủ sở hữu `speaking_submissions.user_id` hoặc Admin; chặn path traversal `SAFE_FILENAME`.
   - `NopBaiController.nopBai` từ chối nộp hộ (`requestedUserId != authenticatedUserId` -> `403`), từ chối câu hỏi không thuộc đề, kiểm tra `user.getIsActive()`.
   - `ExamResultController.layLichSu` & `buildHistoryDetailResponse` chặn `userId` khác phiên với `403`.
7. **Admin Dashboard Analytics & Import/Export thật:** `AdminAnalyticsService` truy vấn tổng hợp trực tiếp trên DB, tách riêng MCQ 0–10, TOEIC 5–495 và S/W tự đánh giá.

---

## 4. Những Vấn đề Còn Tồn tại (Đối chiếu Yêu cầu WP-B → WP-G)

### 4.1. [CRITICAL – WP-B] Lỗ hổng `POST /api/history` tin điểm số từ Client
- **Vị trí:** [`ExamResultController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java#L130-L189) (`luuLichSu`).
- **Chi tiết:** Endpoint `POST /api/history` vẫn nhận trực tiếp `examId`, `totalCorrect`, `totalQuestions`, `score` từ JSON body của Student đã đăng nhập và ghi thẳng vào `exam_results` mà không qua chấm bài server-side.
- **Hiện trạng sử dụng ở Client:** Frontend (`frontend/src/api/index.js`, `ExamRoomPage.jsx`, `HistoryPage.jsx`, `ProgressPage.jsx`) và Postman Collection (`GoToeic.postman_collection.json`) **không còn gọi `POST /api/history`** (toàn bộ luồng nộp bài dùng `POST /api/exam/submit`). Chỉ còn [`ExamResultControllerTest.java`](../../backend/src/test/java/com/nhom5/toeicbackend/ExamResultControllerTest.java#L29-L87) kiểm thử endpoint này.
- **Lưu ý kèm theo ở `NopBaiController`:** Dòng `163–165` hiện từ chối payload có `answeredCount == 0` với `HTTP 400` khi `autoSubmit=false` (`NopBaiApiTest#testNopBaiTrang` đang kỳ vọng `400`, trong khi `ExamRoomPage` gửi `'-'` cho các câu bỏ trống hoặc `autoSubmit: true` khi hết giờ). Cần kiểm tra kỹ sự nhất quán giữa SEC-03 ("nộp bài trắng hợp lệ theo nghiệp vụ hiện tại") và test cũ `NopBaiApiTest`.

### 4.2. [CRITICAL – WP-E] Client có thể thao túng phạm vi câu hỏi & mẫu số (`filterTargetQuestions`)
- **Vị trí:** [`NopBaiServiceImpl.java`](../../backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java#L452-L494) (`filterTargetQuestions`), [`NopBaiController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java#L100-L108), [`ExamRoomPage.jsx`](../../frontend/src/pages/ExamRoomPage.jsx#L506-L538).
- **Chi tiết:**
  - Nếu Client gửi `explicitQuestionIds` (payload `questionIds`), `filterTargetQuestions` ưu tiên dùng thẳng danh sách này và **bỏ qua `skill` / `selectedParts` / chế độ `FULL_TEST`**.
  - Ở `FULL_TEST` (ví dụ đề 100/200 câu), Client chỉ cần gửi `questionIds: [1 câu]` là `scopedQuestions.size() = 1`, đạt `10.0 / 10` và `990 TOEIC` (`totalQuestions = 1`).
  - Ở `PRACTICE`, Client gửi `skill=LISTENING`, `selectedParts=["Part 1"]` nhưng kèm `questionIds` thuộc Part khác vẫn được chấm thay vì bị từ chối hoặc lọc theo đúng phạm vi `Part`/`Skill` hợp lệ ở Server.
  - Ngoài ra cần xử lý tập trung trường hợp `questionIds` có phần tử trùng (hiện `Set` khử trùng ở `filterTargetQuestions` nhưng chưa chuẩn hóa/ràng buộc rõ ràng ở từng mode).

### 4.3. [HIGH – WP-C] Session Staleness, Revocation & Nhất quán kiểm tra `HttpSession`
- **Vị trí:** [`AdminInterceptor.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/AdminInterceptor.java#L34-L41), [`AuthSessionHelper.java`](../../backend/src/main/java/com/nhom5/toeicbackend/config/AuthSessionHelper.java#L135-L142), [`ExamResultController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java#L40-L105), [`AdminExamController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AdminExamController.java#L237-L241).
- **Chi tiết:**
  - `AdminInterceptor` chỉ đọc chuỗi `userRole` lưu trong `HttpSession`, **không kiểm tra tài khoản trong DB (`users`)** xem còn tồn tại, còn `is_active = TRUE` hay vẫn giữ `role = 'ADMIN'` hay không. Nếu Admin bị khóa (`is_active = false`) hoặc hạ quyền xuống `STUDENT`, Session cũ vẫn gọi được hầu hết API `/api/admin/**`, `/api/questions/**`, `/api/exams/**` (ngoại trừ `UserController` có tự check lại DB).
  - `AuthSessionHelper.isAdmin(request)` (được `QuestionController` & `MediaController.streamSpeakingRecording` gọi) cũng chỉ đọc từ Session, chưa đối chiếu trạng thái DB.
  - `ExamResultController` (`GET /api/history`, `/api/history/{id}`, `/api/history/{id}/details`) chỉ đọc `@SessionAttribute("userId")`, **chưa kiểm tra `is_active` trong DB**, nên tài khoản Student đã bị khóa vẫn dùng Session cũ xem được lịch sử/chi tiết thi.
  - `GET /api/history` vẫn nhận `@RequestParam("userId")` (dù từ chối mismatch `403`, Frontend [`index.js`](../../frontend/src/api/index.js#L273-L279) & [`ExamRoomPage.jsx`](../../frontend/src/pages/ExamRoomPage.jsx#L531) vẫn đang gửi `userId` từ Client). Cần chuyển hẳn sang lấy danh tính từ Session ở cả API Client và Backend (với fallback an toàn hoặc giữ backward compatibility có kiểm soát mà không tin `userId` Client).

### 4.4. [MEDIUM-HIGH – WP-D] Map-based DTO, Lộ câu hỏi thuộc đề nháp & Review Gate
- **Vị trí:** [`QuestionDtoMapper.java`](../../backend/src/main/java/com/nhom5/toeicbackend/dto/QuestionDtoMapper.java), [`QuestionController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/QuestionController.java#L60-L84), [`QuestionDAOImpl.java`](../../backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAOImpl.java#L48-L82), [`PracticeController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/PracticeController.java#L93-L96), [`ExamResultController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java#L93-L128).
- **Chi tiết:**
  - `QuestionDtoMapper` hiện trả về `Map<String, Object>` chung chung thay vì các lớp **Typed DTO** tách biệt (`LearnerQuestionDto`, `QuestionReviewDto`, `AdminQuestionDto`, `LearnerStimulusDto`, `StimulusReviewDto`), nên khó kiểm soát contract tĩnh ở compile-time.
  - `QuestionController` (`GET /api/questions`, `GET /api/questions/{id}`) và `PracticeController.startPractice` (khi `examId == null`) gọi `QuestionDAOImpl.getAllQuestions` / `findByFilters` / `getQuestionById` vốn **chưa loại trừ câu hỏi chỉ thuộc đề thi ẩn (`is_public = FALSE`)** khỏi góc nhìn Guest/Student.
  - `ExamResultController.buildHistoryDetailResponse` chưa kiểm tra rõ `exam_results.status == 'SUBMITTED'` trước khi trả `reviewPayload` (nếu tồn tại bản ghi `IN_PROGRESS`, không được phép trả đáp án/giải thích); nhánh fallback khi `nopBaiServiceImpl == null` trả `ExamResultDetail` thô.
  - Ngoài ra cần audit sâu các trường nested trong `LearnerQuestionDto`/`LearnerStimulusDto` (như `documents[].translationVi`, `transcript*`, `passageText` vs ẩn theo câu nghe) để bảo đảm không lọt dữ liệu nhạy cảm.

### 4.5. [HIGH – WP-E2] Thiếu API Thống kê Học viên & Leaderboard Top 10
- **Vị trí:** [`ProgressPage.jsx`](../../frontend/src/pages/ProgressPage.jsx#L19-L46), [`index.js`](../../frontend/src/api/index.js#L285-L287), [`ThongKeController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ThongKeController.java).
- **Chi tiết:**
  - Backend hiện **chưa có** `GET /api/stats/me` (hay `/api/stats/users/{id}`) và **chưa có** `GET /api/leaderboard`.
  - `ProgressPage.jsx` phải tự gọi `GET /api/history` rồi tự cộng/chia ở Frontend, và hiện cũng chưa có biểu đồ tiến độ theo thời gian, tỷ lệ đúng theo Part, Part yếu nhất hay Bảng xếp hạng Top 10.
  - **Cần chuẩn hóa logic so sánh điểm cho Leaderboard:** Trong `exam_results`, có cả `MOCK` (ví dụ Đề 1 2 câu `score` 0–10, Mock 01/02 LR `score` 0–10 & `listeningToeicScore`/`readingToeicScore` 5–495) lẫn `PRACTICE` và `Speaking/Writing` (`score = 0.0` tự đánh giá). Bảng xếp hạng phải chỉ lọc lượt `SUBMITTED` có câu hỏi MCQ (`exam_type = 'MOCK'` với tổng hợp công bằng `MAX` / best score per user hoặc `accuracy = total_correct / total_questions`, loại bỏ S/W tự đánh giá và chống lặp 1 sinh viên nhiều dòng trong Top 10, không lộ `email`/PII).

### 4.6. [MEDIUM – WP-F] Thiếu Cấu hình Production Sẵn sàng (`application-prod.properties`, Cookie Secure, Health Check)
- **Vị trí:** [`backend/src/main/resources/`](../../backend/src/main/resources/), [`AuthController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java#L122-L127), [`SpeakingWritingController.java`](../../backend/src/main/java/com/nhom5/toeicbackend/controller/SpeakingWritingController.java#L28-L108).
- **Chi tiết:**
  - Chưa có `application-prod.properties` riêng cho hồ sơ Production (`Secure` cookie, HTTPS/reverse-proxy `forward-headers-strategy`, CORS domain cụ thể không wildcard).
  - `AuthController.logout` tự dựng `ResponseCookie` với `.httpOnly(true).sameSite("Lax")` nhưng chưa cấu hình `.secure(...)` động theo property/profile khi chạy HTTPS Production.
  - Chưa có endpoint Health Check cho Backend + DB (chưa có `spring-boot-starter-actuator` hoặc `/api/health`).
  - Lưu trữ upload (`app.upload.dir`, mặc định `uploads` tương đối thư mục làm việc) cần tài liệu/cấu hình rõ đường dẫn tuyệt đối bền vững khi triển khai Production.
  - Ghi nhận thêm từ `QA_HANDOFF_VERIFICATION_REPORT`: `OpenApiConfig.java` chưa khai báo động `securitySchemes` (`sessionAuth`, `csrfToken`), và Gmail SMTP thật chưa chạy end-to-end.

---

## 5. Danh sách File Dự kiến Cần Sửa / Tạo Theo Từng WP

| WP | Mục tiêu | File dự kiến sửa / tạo |
|---|---|---|
| **WP-B** | Bảo vệ nộp bài & chấm điểm (`POST /api/history`, `/api/exam/submit`) | **Sửa:** `ExamResultController.java` (gỡ hoặc vô hiệu hóa hoàn toàn đường ghi điểm giả từ client `POST /api/history`), `NopBaiController.java`, `NopBaiServiceImpl.java`, `ExamResultControllerTest.java`, `NopBaiApiTest.java`, `docs/api/openapi.json` (nếu bỏ `POST /api/history`).<br>**Thêm test:** `WpBSecureSubmissionTest.java` (`SEC-01`–`SEC-05`). |
| **WP-C** | Gia cố Session, kiểm tra DB active/role & IDOR | **Tạo:** `SessionAuthenticationService.java` (hoặc chuẩn hóa trong `AuthSessionHelper` + Spring Component được inject vào `AdminInterceptor` và các Controller).<br>**Sửa:** `WebConfig.java`, `AdminInterceptor.java`, `AuthSessionHelper.java`, `ExamResultController.java`, `AdminExamController.java`, `QuestionController.java`, `MediaController.java`, `frontend/src/api/index.js` (bỏ truyền `userId` không cần thiết trong `historyApi`/`examApi.submit`), `frontend/src/pages/ExamRoomPage.jsx`.<br>**Thêm test:** `WpCSessionAndIdorTest.java`. |
| **WP-D** | Typed DTO & Bảo vệ dữ liệu người học | **Tạo:** `dto/question/LearnerQuestionDto.java`, `dto/question/QuestionReviewDto.java`, `dto/question/AdminQuestionDto.java`, `dto/stimulus/LearnerStimulusDto.java`, `dto/stimulus/StimulusReviewDto.java`, `dto/stimulus/StimulusDtoMapper.java` (giữ `QuestionDtoMapper` tương thích / chuyển đổi gọn).<br>**Sửa:** `QuestionDtoMapper.java`, `ExamController.java`, `QuestionController.java`, `PracticeController.java`, `NopBaiServiceImpl.java`, `ExamResultController.java`, `QuestionDAO.java`, `QuestionDAOImpl.java`, `AdminExamService.java`.<br>**Thêm test:** `WpDTypedDtoProtectionTest.java`. |
| **WP-E** | Chặn thao túng phạm vi câu hỏi & mẫu số | **Sửa:** `NopBaiServiceImpl.java` (`filterTargetQuestions`, `FULL_TEST` vs `PRACTICE` validation), `NopBaiController.java`, `ExamRoomPage.jsx` (chỉ gửi tham số hợp lệ theo mode), `QuestionDAOImpl.java`.<br>**Thêm test:** `WpEExamScopeGradingTest.java`. |
| **WP-E2** | Student Stats & Top 10 Leaderboard API + UI | **Tạo:** `StudentStatsController.java`, `StudentStatsService.java` (hoặc DAO/Service tách rõ), `WpE2StatsAndLeaderboardTest.java`.<br>**Sửa:** `frontend/src/api/index.js`, `frontend/src/pages/ProgressPage.jsx` (tích hợp `/api/stats/me` & `/api/leaderboard`, giữ nguyên phong cách UI hiện tại), `SwaggerDocTest.java`, `docs/api/openapi.json`. |
| **WP-F** | Cấu hình Production, Health Check & Media Storage | **Tạo:** `backend/src/main/resources/application-prod.properties`, `HealthController.java` (hoặc Actuator), `docs/deployment/PRODUCTION_READINESS_GUIDE.md` (hoặc cập nhật `DEPLOYMENT_GUIDE.md` + `RELEASE_CHECKLIST.md` + `.env.example`).<br>**Sửa:** `backend/src/main/resources/application.properties`, `AuthController.java` (cookie `secure` theo env/request), `WebConfig.java`, `WpFProductionReadinessTest.java`. |
| **WP-G** | Nghiệm thu & Hồi quy toàn hệ thống | **Chạy & Tạo:** JUnit toàn bộ, `npm run build`, QA trên `toeic_web_qa`, Browser Regression (Guest/Student/Admin), tạo `docs/qa/FINAL_CODE_ACCEPTANCE_REPORT.md`. |

---

## 6. Quan hệ Phụ thuộc Giữa Các Work Package

```text
WP-A (Audit Baseline - Read-only)
  │
  ▼
WP-B (Secure Submission & Remove/Lock Client Scoring POST /api/history)
  │
  ▼
WP-C (Unified DB-backed Session Auth, Revocation & IDOR Elimination)
  │
  ├───────────────────────────────┐
  ▼                               ▼
WP-D (Typed DTO & Leak Guards)   WP-E (Server-Enforced Exam Scope & Grading)
  │                               │
  └───────────────┬───────────────┘
                  ▼
WP-E2 (Student Stats /api/stats/me & Leaderboard /api/leaderboard)
                  │
                  ▼
WP-F (Production Profile, Cookie Secure, CORS, Storage & Health Check)
                  │
                  ▼
WP-G (Full Regression: JUnit + Vite Build + PostgreSQL toeic_web_qa + Browser + Report)
```

- **Lý do thứ tự:**
  - `WP-B` khóa cửa ghi điểm giả trước tiên để đảm bảo toàn bộ dữ liệu sinh mới từ DB sạch.
  - `WP-C` chuẩn hóa lớp xác thực Session gắn DB dùng chung (`AdminInterceptor`, `ExamResultController`, `QuestionController`, `MediaController`), là nền tảng cho `WP-D` (phân quyền review `SUBMITTED` + owner) và `WP-E2` (`/api/stats/me`).
  - `WP-D` và `WP-E` đều tác động trực tiếp vào `NopBaiServiceImpl`, `ExamController`, `QuestionController`, nên thực hiện nối tiếp sau `WP-C` giúp tránh xung đột refactor DTO và scope chấm điểm.
  - `WP-E2` phụ thuộc vào tính chuẩn hóa của `exam_results` và `user_exam_details` sau `WP-B` & `WP-E` để thống kê & xếp hạng chính xác.
  - `WP-F` tổng hợp toàn bộ endpoint & bảo mật cookie/CORS mới để đóng gói profile Production.

---

## 7. Kế hoạch Kiểm thử Baseline & Mở rộng

### 7.1. Baseline Surefire XML Hiện tại (Đã xác minh trực tiếp từ 23 file XML trong `backend/target/surefire-reports/`)

- **Tổng số test hiện tại:** **`102` tests** · **`0` failures** · **`0` errors** · **`0` skipped** (tất cả 23 suite đều xanh, chạy trên H2 `MODE=PostgreSQL`).
  - `AdminCrudTest (3)`, `BackendTest (10)`, `DangNhapTest (3)`, `ExamResultControllerTest (5)`, `LoginTest (2)`, `LuongNghiepVuTest (3)`, `MockTest01Full4SkillsTest (5)`, `MockTestExpansionSplitTest (2)`, `NopBaiApiTest (3)`, `NopBaiTest (2)`, `SpaRoutingTest (2)`, `SwaggerDocTest (1)`, `ToeicBackendApplicationTests (4)`, `Wp2SecurityAndExamTest (9)`, `Wp3DatabaseAndDatasetTest (6)`, `Wp4AccountProfileTest (6)`, `Wp4aCsrfSecurityTest (6)`, `Wp4bSmtpIntegrationTest (5)`, `Wp61AdminDashboardAuthTest (5)`, `Wp62UserManagementTest (5)`, `Wp63QuestionBankManagementTest (4)`, `Wp64ExamManagementTest (3)`, `Wp7AnalyticsImportExportTest (8)`.

### 7.2. Ma trận Kiểm thử Bổ sung Cho Các WP Tiếp theo

1. **WP-B (`SEC-01` → `SEC-05`):**
   - Client gửi điểm giả tới `/api/history` -> bị từ chối (`404`/`405` nếu đã gỡ `POST` hoặc bỏ qua hoàn toàn trường điểm client); kiểm tra DB `exam_results` không phát sinh dòng giả.
   - Nộp bài bình thường & `submissionId` trùng lặp qua `/api/exam/submit`.
   - Kiểm tra câu hỏi sai đề / câu hỏi trùng ID không làm lệch mẫu số.
   - Làm rõ và test nộp bài trắng / `autoSubmit`.
2. **WP-C (Session & IDOR):**
   - Student A truy cập/gửi `userId` của Student B ở `/api/history*`, `/api/exam/*/draft`, `/api/media/recordings/*`, `/api/exam/submit`, `/api/auth/profile`.
   - Admin hoặc Student bị khóa (`is_active = false`) hoặc hạ role (`ADMIN -> STUDENT`) trong DB khi đang giữ Session cũ -> bị chặn `401`/`403` ngay ở lần gọi kế tiếp và session bị invalidate.
   - CSRF thiếu/sai bị chặn `403`.
3. **WP-D (Typed DTO & Leak Prevention):**
   - Negative JSONPath assertions trên `/api/questions`, `/api/questions/{id}`, `/api/exams/{id}`, `/api/exam/info/{id}`, `/api/practice/start`: tuyệt đối không có `correctAnswer`, `explanation`, `explanationDetail`, `sampleAnswer`, `rubric`, `transcriptEn`, `transcriptVi`, `translationVi` (kể cả bên trong `stimuli` và `documents`).
   - Review endpoint chỉ trả đáp án/giải thích khi `status = SUBMITTED` và đúng chủ sở hữu/Admin.
   - Không lộ câu hỏi thuộc đề nháp (`is_public = FALSE`) cho Guest/Student.
4. **WP-E (Exam Scope & Grading):**
   - Đề 100 câu (`FULL_TEST`) chỉ gửi `questionIds` 10 câu -> Server chấm đủ toàn bộ câu hợp lệ của đề (`totalQuestions` tính từ đề/section chuẩn).
   - `PRACTICE` đúng Part -> chấm đúng tập Part; `PRACTICE` kèm `questionId` ngoài Part/đề -> bị từ chối.
   - Sai `skill`/`sectionMode`, gửi đè Speaking/Writing vào điểm MCQ -> bảo đảm tách bạch.
5. **WP-E2 (Stats & Leaderboard):**
   - `/api/stats/me` lọc `7d`, `30d`, `all`; không lịch sử; nhiều lượt; Part chưa có dữ liệu; không trộn S/W tự đánh giá vào điểm trung bình MCQ; cô lập IDOR.
   - `/api/leaderboard` chỉ xếp hạng lượt thi hợp lệ, xử lý tie score, không lặp cùng 1 user, không lộ `email`/PII.
6. **WP-F & WP-G:**
   - Test profile `prod` (`Secure` cookie flag, CORS không wildcard, `/api/health` hoặc Actuator health).
   - Chạy toàn bộ JUnit (`mvn clean test`), `npm run build`, PostgreSQL QA (`toeic_web_qa`, không đụng `toeic_web_db`), Browser regression (Guest, Student, Admin) và chốt `docs/qa/FINAL_CODE_ACCEPTANCE_REPORT.md`.
