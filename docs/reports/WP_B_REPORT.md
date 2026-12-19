# BÁO CÁO NGHIỆM THU WORK PACKAGE B (WP-B) – SECURE EXAM SUBMISSION & RESULT INTEGRITY

- **Dự án:** GoToeic – Website ôn luyện TOEIC 4 kỹ năng (`Client–Server`)
- **Phạm vi thực hiện:** Chỉ **WP-B** (dựa trên [`docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md))
- **Trạng thái:** **HOÀN TẤT IMPLEMENTATION & KIỂM THỬ TỰ ĐỘNG – CHỜ NGHIỆM THU TRƯỚC KHI QUA WP-C**

---

## 1. Tóm tắt Mục tiêu WP-B

Khắc phục lỗ hổng nghiêm trọng nơi Client có thể tự gửi điểm (`score`, `totalCorrect`, `totalQuestions`) trực tiếp lên `POST /api/history` để ghi vào bảng `exam_results`, đồng thời siết chặt xác thực đầu vào của luồng nộp bài chính thức `POST /api/exam/submit` (và alias `POST /api/nopbai/nopBai`), đảm bảo:

1. Không có API nào cho phép Client tự áp đặt `score`, `totalCorrect`, hoặc `totalQuestions` vào Database.
2. Toàn bộ kết quả làm bài chỉ được chấm tại Backend dựa trên đáp án gốc trong Database (`questions.correct_answer`) qua `NopBaiServiceImpl.nopBaiFull(...)`.
3. Giữ nguyên hoạt động của `GET /api/history`, `GET /api/history/{id}`, `GET /api/history/{id}/details`, Frontend `ExamRoomPage` / `HistoryPage` / `ProgressPage` / `ExamResultPage`, Postman collection và mọi luồng làm bài Listening, Reading, Speaking, Writing, Practice.

---

## 2. Các File Đã Kiểm Tra

- **Backend Controllers & Services & DAOs:**
  - `backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/dao/ExamResultDAO.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/dao/ExamResultDAOImpl.java`
- **Frontend & API Docs & Schema:**
  - `frontend/src/api/index.js` và các trang sử dụng API lịch sử/nộp bài (`ExamRoomPage.jsx`, `HistoryPage.jsx`, `ProgressPage.jsx`, `ExamResultPage.jsx`)
  - `docs/api/GoToeic.postman_collection.json`
  - `docs/api/openapi.json`
  - `docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md`
  - `backend/src/test/resources/schema.sql` & `backend/src/test/resources/data.sql`
- **Backend Automated Tests:**
  - `backend/src/test/java/com/nhom5/toeicbackend/CsrfTestSupport.java`
  - `backend/src/test/java/com/nhom5/toeicbackend/ExamResultControllerTest.java`
  - `backend/src/test/java/com/nhom5/toeicbackend/NopBaiApiTest.java`
  - `backend/src/test/java/com/nhom5/toeicbackend/Wp2SecurityAndExamTest.java`
  - `backend/src/test/java/com/nhom5/toeicbackend/SwaggerDocTest.java`

---

## 3. Các File Đã Sửa / Tạo / Xóa

| Thao tác | File | Mô tả ngắn |
|---|---|---|
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java` | Gỡ bỏ hoàn toàn endpoint `@PostMapping luuLichSu` (`POST /api/history`) và helper `soNguyen`/`soThuc`; giữ nguyên `GET /api/history`, `GET /api/history/{id}`, `GET /api/history/{id}/details`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java` | Siết kiểm tra kiểu và miền hợp lệ cho `questionIds`, `flaggedIds`, `durationSeconds`; loại bỏ helper `toIntList` không còn sử dụng. |
| **Sửa** | `docs/api/openapi.json` | Gỡ bỏ operation `"post"` (`luuLichSu`) đã xóa khỏi đường dẫn `"/api/history"`. |
| **Sửa** | `backend/src/test/java/com/nhom5/toeicbackend/ExamResultControllerTest.java` | Cập nhật `TC_HIS_01..05` để kiểm chứng `POST /api/history` bị chặn (`405 Method Not Allowed`), luồng tạo lịch sử hợp lệ đi qua `POST /api/exam/submit`, và các API `GET /api/history*` vẫn hoạt động bình thường. |
| **Tạo** | `backend/src/test/java/com/nhom5/toeicbackend/WpBSecureSubmissionTest.java` | Bổ sung 5 test case bảo mật `SEC-01` -> `SEC-05`. |
| **Tạo** | `docs/reports/WP_B_REPORT.md` | Báo cáo nghiệm thu WP-B này. |

*(Không xóa file mã nguồn hay tài nguyên nào; không chỉnh sửa Database schema hay dữ liệu PostgreSQL `toeic_web_db` / `toeic_web_qa`.)*

---

## 4. Mô Tả Chi Tiết Thay Đổi

### 4.1. Gỡ bỏ hoàn toàn `POST /api/history` trong `ExamResultController.java`
- Trước WP-B, `luuLichSu(...)` nhận `score`, `totalCorrect`, `totalQuestions` từ JSON body của Client và ghi thẳng vào `exam_results` thông qua `examResultDAO.saveAndGetId(r)`.
- Sau kiểm tra toàn bộ repo:
  - Frontend (`frontend/src/api/index.js`) chỉ gọi `POST /api/exam/submit`, `GET /api/history`, `GET /api/history/{id}/details`; không gọi `POST /api/history`.
  - Postman (`docs/api/GoToeic.postman_collection.json`) chỉ gọi `POST /api/exam/submit`, `GET /api/history`, `GET /api/history/{{historyId}}/details`.
- Sau khi gỡ `@PostMapping luuLichSu(...)` (và `soNguyen`/`soThuc`):
  - Gọi `POST /api/history` với CSRF token hợp lệ trả về **`405 Method Not Allowed`** (Spring MVC giữ nguyên `@GetMapping` cho `GET /api/history` và `SwaggerDocTest` vẫn kiểm tra `$.paths['/api/history']` thành công).
  - Gọi `POST /api/history` thiếu/sai CSRF trả về **`403 Forbidden`** qua `CsrfInterceptor`.
  - `GET /api/history`, `GET /api/history/{id}`, `GET /api/history/{id}/details` giữ nguyên hành vi và dữ liệu trả về.

### 4.2. Siết chặt xác thực đầu vào trên `POST /api/exam/submit` (và `/api/nopbai/nopBai`)
- `NopBaiController.java`:
  - `questionIds`: nếu khác `null`, bắt buộc phải là mảng (`Collection<?>`) và **mọi phần tử** phải là số nguyên (`Integer`/`Long`/chuỗi số nguyên) thuộc danh sách câu hỏi của đề (`questionById`); từ chối (`400 Bad Request`) ngay khi có chuỗi không phải mảng (vd. `"1,2"`), phần tử không phải số nguyên (`"invalid"`), hoặc `questionId` lạ/sai đề.
  - `flaggedIds`: nếu khác `null`, bắt buộc là mảng chứa số nguyên hợp lệ (nếu sai kiểu trả `400 Bad Request`) và chỉ giữ lại các ID thuộc `questionById`.
  - `durationSeconds`: nếu khác `null`, bắt buộc là số nguyên không âm (`>= 0`), từ chối `400 Bad Request` nếu âm hoặc sai định dạng.
  - `toInteger(...)`: chỉ chấp nhận số nguyên chính xác (`Integer`, `Long` trong giới hạn `int`, hoặc `String` số nguyên), không tự làm tròn `Double` xuống `int`.
- `NopBaiServiceImpl.nopBaiFull(...)`:
  - Không đọc `score`, `totalCorrect`, `totalQuestions`, `scoreToeic`, `listeningToeicScore`, `readingToeicScore` từ payload Client; mọi điểm số và chi tiết đúng/sai đều được tính trực tiếp từ `questions.correct_answer` trong Database.
  - Với Speaking/Writing (`questionType` = `SPEAKING`/`WRITING`), giữ nguyên `is_correct = NULL` (`dbDetail.setCorrect(null)`) và `gradingSummary.selfEvaluationOnly = true`.
  - Giữ nguyên cơ chế `submissionId` idempotent (`UNIQUE (user_id, exam_id, submission_id)`) và xử lý `DuplicateKeyException` trả về kết quả đã lưu cùng `duplicateIgnored = true`.

---

## 5. Kết Quả Kiểm Thử Tự Động (Sau Edit Cuối Cùng)

### 5.1. Lệnh đã chạy
```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\backend
.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"
```

### 5.2. Kết quả thực tế
- **Trạng thái:** **`BUILD SUCCESS`** (`Total time: 01:26 min`)
- **Biên dịch sạch:** `82` main source files + `25` test source files (`Java 21`, Spring Boot `4.1.2`, H2 `MODE=PostgreSQL`).
- **Tổng số JUnit tests:** **`107` tests run · `0` failures · `0` errors · `0` skipped** across **24 test suites**:
  - `AdminCrudTest`: 3/3 PASS
  - `BackendTest`: 10/10 PASS
  - `DangNhapTest`: 3/3 PASS
  - `ExamResultControllerTest`: 5/5 PASS *(đã cập nhật `TC_HIS_01..05`)*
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
  - `WpBSecureSubmissionTest`: 5/5 PASS *(mới: `SEC-01` -> `SEC-05`)*

### 5.3. Ma trận Test Case Bảo Mật Mới (`WpBSecureSubmissionTest`)
1. **`SEC-01`:** Gửi `score: 10.0` giả lên `POST /api/history` bị chặn (`405` khi có CSRF, `403` khi thiếu CSRF, 0 dòng DB); gửi `score: 10.0, totalCorrect: 2, scoreToeic: 990` kèm đáp án sai lên `POST /api/exam/submit` vẫn bị Backend chấm `0.0` (`0/2`, `readingToeicScore: 0`, `listeningToeicScore: 0`) và ghi đúng vào `exam_results`.
2. **`SEC-02`:** Nộp bài MCQ qua alias `/api/nopbai/nopBai` chấm đúng từ DB (`5.0`, `1/2`); nộp bài Speaking/Writing giữ nguyên `is_correct IS NULL` và `gradingSummary.selfEvaluationOnly = true`.
3. **`SEC-03`:** Nộp bài trắng thủ công (`answers: {}` hoặc toàn `"-"` với `autoSubmit: false`) bị từ chối `400 Bad Request` và không ghi DB; `autoSubmit: true` khi hết giờ lưu hợp lệ `0.0` (`0/2`) với 2 dòng `user_exam_details`.
4. **`SEC-04`:** `questionId` thuộc đề thi khác hoặc không tồn tại (`999999`) trong `answers`, `questionIds`, `writingResponses`, `speakingResponses`, hoặc `questionIds` sai kiểu bị từ chối `400 Bad Request`; trùng `[1, 1]` trong `questionIds` không làm nhân đôi mẫu số (`totalQuestions = 1`).
5. **`SEC-05`:** Gửi lặp cùng `submissionId` (kể cả khi đổi đáp án) trả về đúng `resultId` ban đầu với `duplicateIgnored = true`, chỉ có đúng `1` dòng `exam_results` và `2` dòng `user_exam_details`.

---

## 6. Xác Nhận Không Ảnh Hưởng Chức Năng Cũ & Rủi Ro Còn Lại

### 6.1. Xác nhận tương thích luồng hiện tại
- `GET /api/history`, `GET /api/history/{id}`, `GET /api/history/{id}/details` hoạt động bình thường (`ExamResultControllerTest`, `LuongNghiepVuTest`).
- Luồng nộp bài `POST /api/exam/submit` và `/api/nopbai/nopBai` cho MCQ (Listening/Reading), `PRACTICE` chọn Part, `SPEAKING`/`WRITING`, và `autoSubmit` khi hết giờ tiếp tục PASS đầy đủ (`NopBaiApiTest`, `NopBaiTest`, `BackendTest`, `Wp2SecurityAndExamTest`, `MockTest01Full4SkillsTest`).
- `SwaggerDocTest` và toàn bộ 24 JUnit test suite đều xanh sau thay đổi.

### 6.2. Những vấn đề chưa giải quyết / ngoài phạm vi WP-B (thuộc WP-C -> WP-G)
- **WP-C (Session Auth, RBAC & IDOR):** `AdminInterceptor` vẫn kiểm tra role từ `HttpSession` chưa đối chiếu realtime trạng thái `is_active`/`role` trong DB; một số endpoint như `/api/exam/*/draft`, `/api/media/recordings/*`, `/api/exam/{id}/questions`, `QuestionController` cần chuẩn hóa Session/DB auth trong WP-C.
- **WP-D (Typed DTO & Leak Prevention):** Tách DTO sạch không rò rỉ trường đáp án/lời giải cho Guest/Student và siết quyền Review theo `status = SUBMITTED` sẽ thực hiện trong WP-D.
- **WP-E (Exam Question Scope & Grading):** Cơ chế `filterTargetQuestions` cho phép truyền `questionIds` khi `sectionMode = FULL_TEST` (có thể thu hẹp phạm vi chấm trong Full Test nếu Client tự sửa `questionIds`) sẽ được khóa chuẩn hóa tại WP-E.
- **WP-E2 / WP-F / WP-G:** API thống kê học viên `/api/stats/me`, `/api/leaderboard`, cấu hình production profile (`prod`), `npm run build`, và regression test trên PostgreSQL QA (`toeic_web_qa`) và trình duyệt sẽ lần lượt triển khai ở các WP tương ứng.
