# BÁO CÁO NGHIỆM THU WORK PACKAGE E (WP-E) – SECURE EXAM QUESTION SCOPE & GRADING

- **Dự án:** GoToeic – Website ôn luyện TOEIC 4 kỹ năng (`Client–Server`)
- **Phạm vi thực hiện:** Chỉ **WP-E** (dựa trên [`docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md) và kết quả WP-A/WP-B/WP-C)
- **Trạng thái:** **HOÀN TẤT IMPLEMENTATION & KIỂM THỬ TỰ ĐỘNG – CHỜ NGHIỆM THU TRƯỚC KHI QUA WP-D**

---

## 1. Audit Ban Đầu (Giai đoạn A)

Trước khi chỉnh sửa code, đã kiểm tra toàn bộ luồng tạo lượt làm bài, lấy câu hỏi, lưu draft, khôi phục và nộp bài trên cả Backend, Frontend và Database:

- **Backend:** `NopBaiController.java`, `NopBaiService.java`, `NopBaiServiceImpl.java`, `PracticeController.java`, `QuestionDAOImpl.java`, `ExamSectionDAOImpl.java`, `ExamDraftDAOImpl.java`, `AuthSessionHelper.java`.
- **Frontend:** `ExamRoomPage.jsx`, `HomePage.jsx`, `frontend/src/api/index.js`.
- **Database tables:** `exams`, `exam_sections`, `exams_questions`, `questions`, `parts`, `topics`, `exam_results`, `user_exam_details`, `exam_drafts`.
- **Cách hệ thống vận hành trước WP-E:**
  - `FULL_TEST` toàn đề (`launchLegacyExam`): gọi `GET /api/exams/{examId}` -> `sectionMode = "FULL_TEST"`, `skill = "ALL"`, `selectedParts = []`, gửi toàn bộ `questionIds`.
  - `FULL_TEST` theo Section (`launchFullSection`): gọi `GET /api/exams/{examId}?skill=...` -> `sectionMode = "FULL_TEST"`, `skill = LISTENING|READING|SPEAKING|WRITING`, `selectedParts = meta.parts`.
  - `PRACTICE` (`launchPracticeSession`): gọi `POST /api/practice/start` với `{ examId, parts, topicId, levelId, limit, timed, durationMinutes }`. Backend lọc qua `QuestionDAO.findQuestionsForExamFiltered` và cắt theo `limit` (`sliceRespectingStimulus`), nhưng trước WP-E không gắn token/ràng buộc phiên cho tập câu hỏi đã cấp, và Frontend cũng chưa truyền `topicId`/`levelId`/`limit` khi submit.
  - Postman (`GoToeic.postman_collection.json` bước `2.4`) hỗ trợ gọi trực tiếp `POST /api/exam/submit` với `sectionMode = "PRACTICE"`, `skill = "READING"`, `selectedParts = ["Part 5"]`, `questionIds = [id]`.

---

## 2. Nguyên Nhân Vấn Đề

1. **Ưu tiên `explicitQuestionIds` mù quáng trong `NopBaiServiceImpl.filterTargetQuestions()`:**
   - Khi Client gửi bất kỳ danh sách `questionIds` nào (dù chỉ 1 hoặc 10 câu trên đề 100/200 câu), `filterTargetQuestions()` dùng thẳng `allowed = new LinkedHashSet<>(explicitQuestionIds)` và bỏ qua toàn bộ `skill`, `selectedParts` và phạm vi `FULL_TEST` của đề.
2. **Thiếu đối chiếu `exam_sections` và `selectedParts`/`skill` trong `FULL_TEST`:**
   - Chưa kiểm tra `skill` hoặc `selectedParts` có tương thích với đề thi / section hay không; chưa chặn việc cố tình bỏ sót Section khi nộp `FULL_TEST` toàn bộ đề (`skill = ALL`/`MIXED`).
3. **Thiếu ràng buộc điều kiện `PRACTICE` ở server khi nộp bài:**
   - `NopBaiController` / `NopBaiServiceImpl` chưa nhận và xác minh `topicId`, `levelId`, `limit`, hay danh sách câu hỏi đã cấp từ `POST /api/practice/start`; cho phép nộp câu hỏi ngoài Part/Topic/Level hoặc bỏ qua chọn lọc Part.
   - `PracticeController.startPractice` khi `examId == null` gọi `findByFilters(...)` chưa loại trừ câu hỏi chỉ gắn với đề thi ẩn (`is_public = FALSE`).
4. **Kiểm tra chéo nhóm câu trả lời (`Stage D`):**
   - `rawAnswers` trong `NopBaiController` chưa chặn trường hợp câu hỏi `SPEAKING`/`WRITING` bị gửi vào map `answers` (MCQ), và `NopBaiServiceImpl` chưa kiểm tra toàn bộ key trong `dsDapAnDaChon`/`writingResponses`/`speakingResponses` phải nằm đúng trong tập `scopedQuestions` sau khi server chốt phạm vi.

---

## 3. Giải Pháp Đã Triển Khai

### 3.1. Bảo vệ `FULL_TEST` (`NopBaiServiceImpl`)
- Server luôn tự dựng danh sách câu hỏi chuẩn từ Database (`exams_questions` theo `order_index ASC, q.id ASC`) và đối chiếu cấu trúc `exam_sections`:
  - **Làm toàn đề (`skill` rỗng / `ALL` / `MIXED`):** Lấy toàn bộ câu hỏi của đề (`allExamQuestions`). Nếu Client gửi `selectedParts` không khớp đề hoặc cố loại bỏ một Section khỏi đề đa kỹ năng -> từ chối `400 Bad Request`. Mọi `questionIds` con hoặc trùng lặp từ Client tuyệt đối không thu nhỏ hay nhân đôi mẫu số (`totalQuestions` luôn bằng tổng câu thực của đề).
  - **Làm theo Section (`LISTENING`, `READING`, `SPEAKING`, `WRITING`):** Kiểm tra Section/câu hỏi thực sự tồn tại trong đề (`400` nếu không khớp), kiểm tra `selectedParts` & `explicitQuestionIds` không chứa Part/câu hỏi ngoài kỹ năng đó (`400`), và luôn chấm đủ toàn bộ câu hỏi của Section từ DB.
- Mọi câu bỏ trống/chưa trả lời vẫn nằm trong mẫu số chấm điểm (`user_exam_details` lưu đầy đủ).

### 3.2. Bảo vệ `PRACTICE` (`PracticeController`, `AuthSessionHelper`, `NopBaiController`, `NopBaiServiceImpl`, `ExamRoomPage.jsx`)
- Khi khởi tạo luyện tập qua `POST /api/practice/start`:
  - Validate `examId`, `skill`, `parts`, `topicId`, `levelId`, `limit >= 0`, `durationMinutes >= 0`.
  - Khi `examId == null`, dùng `QuestionDAO.findPublicBankByFilters(topicId, levelId)` để loại trừ câu hỏi chỉ thuộc đề thi ẩn (`is_public = FALSE`).
  - Sinh `practiceToken` (UUID) gắn vào `HttpSession` (`AuthSessionHelper.IssuedPracticeScope`, giữ tối đa 12 lượt/session) ghi nhận `{ examId, skill, parts, topicId, levelId, limit, issuedQuestionIds }` và trả `practiceToken` về Frontend.
- Khi nộp bài ở `PRACTICE`:
  - Bắt buộc có ít nhất một tiêu chí phạm vi (`selectedParts`, `skill` cụ thể, `topicId`, `levelId`, hoặc `practiceToken`).
  - Lọc `allowedPool` trực tiếp từ DB của đề theo đúng `selectedParts`, `skill`, `topicId`, `levelId`.
  - Nếu có `practiceToken`: xác thực token khớp `HttpSession` + `examId` + bộ lọc, đối chiếu `questionIds` không nằm ngoài tập đã cấp, và khóa tập chấm đúng bằng `issuedQuestionIds` theo thứ tự DB (không làm mất khả năng luyện tập giới hạn 10 câu, đồng thời chặn cắt giảm từ 10 xuống 2 câu).
  - Nếu gọi trực tiếp `/api/exam/submit` không qua `/api/practice/start` (tương thích Postman `2.4` / API client): kiểm tra mọi ID trong `questionIds` thuộc `allowedPool`, khử trùng lặp giữ nguyên thứ tự DB, và kiểm tra không vượt `limit` (nếu truyền).

### 3.3. Bảo vệ câu trả lời & Speaking/Writing (`Stage D`)
- Chặn `sectionMode` không hợp lệ (`FULL_TEST` / `PRACTICE`), chặn câu hỏi `SPEAKING`/`WRITING` gửi vào `answers` (`MCQ`), chặn câu trả lời/bài viết/bản ghi nằm ngoài `scopedQuestions` sau chốt phạm vi, và chặn trùng ID giữa các nhóm câu trả lời (`answers`, `writingResponses`, `speakingResponses`).
- Bảo toàn nguyên vẹn Speaking/Writing: lưu `speaking_submissions`/`writing_submissions` và `user_exam_details` với `is_correct IS NULL`, không đưa Speaking/Writing tự đánh giá vào mẫu số hoặc điểm MCQ.
- Không thay đổi cấu trúc bảng Database.

---

## 4. File Tạo Mới, Sửa, Xóa

| Thao tác | File | Mô tả |
|---|---|---|
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAO.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAOImpl.java` | Bổ sung `findPublicBankByFilters(topicId, levelId)` loại bỏ câu hỏi chỉ nằm trong đề nháp ẩn (`is_public = FALSE`). |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/config/AuthSessionHelper.java` | Bổ sung `IssuedPracticeScope`, `storePracticeScope`, `findPracticeScope` lưu tập câu hỏi Practice trong `HttpSession`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/PracticeController.java` | Validate chặt bộ lọc Practice, lọc public bank khi `examId == null`, cấp & lưu `practiceToken` theo `HttpSession`. |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiService.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java` | Thay thế `filterTargetQuestions` bằng `resolveScopedQuestions` chuẩn hóa `FULL_TEST` & `PRACTICE`, kiểm tra `exam_sections`/`Topic`/`Level`, bổ sung `validateSubmissionResponsesAgainstScope` (`Stage D`). |
| **Sửa** | `backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java` | Validate `sectionMode`, `topicId`, `levelId`, `limit`, `practiceToken`, chặn câu hỏi non-MCQ trong `answers`. |
| **Sửa** | `frontend/src/api/index.js`<br>`frontend/src/pages/ExamRoomPage.jsx` | Truyền thêm `topicId`, `levelId`, `limit`, `practiceToken` khi nộp bài `PRACTICE`; đồng bộ `selectedParts` theo thực tế đề khi mở Section; rebuild `static/`. |
| **Sửa** | `backend/src/test/java/com/nhom5/toeicbackend/WpBSecureSubmissionTest.java` | Cập nhật `SEC-04` bước 6 ghi rõ `"sectionMode": "PRACTICE", "selectedParts": ["Part 5"]` để phản ánh đúng luật `FULL_TEST` vs `PRACTICE` sau WP-E (không bỏ bớt assertion). |
| **Tạo** | `backend/src/test/java/com/nhom5/toeicbackend/WpESecureQuestionScopeTest.java` | Bộ test WP-E bao phủ đầy đủ `FULL-01..08`, `PRAC-01..08`, `SW-01..04`. |
| **Tạo** | `docs/qa/WP_E_REPORT.md` | Báo cáo nghiệm thu WP-E này. |

*(Không xóa file mã nguồn hay tài nguyên nào; không thay đổi schema/dữ liệu `toeic_web_db` hay `toeic_web_qa`.)*

---

## 5. Kết Quả Từng Nhóm Test Mới (`WpESecureQuestionScopeTest`)

| Nhóm | Kịch bản đã xác minh (HTTP + Database) | Kết quả |
|---|---|---|
| **FULL_TEST (`FULL-01..08`)** | `FULL-01`: Section 100 câu, client gửi 10 `questionIds` -> chấm đủ 100 (`totalQuestions=100`, `score=1.0`, `100` dòng `user_exam_details`).<br>`FULL-02`/`03`: `questionIds`/`answers` thuộc đề khác (public/hidden) hoặc `999999` -> `400`, 0 dòng DB.<br>`FULL-04`: Trùng `questionIds` trong `FULL_TEST` -> vẫn giữ mẫu số `100`.<br>`FULL-05`: Trả lời 5/100 câu -> 95 câu bỏ trống có `is_correct=0` (`score=0.5`).<br>`FULL-06`: `skill=SPEAKING` trên đề L&R hoặc `selectedParts` sai kỹ năng/sai đề -> `400`.<br>`FULL-07`: Đề 2 Section (120 câu) cố gửi `questionIds` chỉ 1 Section -> vẫn chấm đủ `120` (`listeningTotal=100`, `readingTotal=20`); cố gửi `selectedParts` bỏ Section hoặc gửi đáp án Section khác -> `400`.<br>`FULL-08`: `autoSubmit=true` với `answers=null` trên 100 câu -> `200` (`score=0.0`, `100` chi tiết). | **PASS** |
| **PRACTICE (`PRAC-01..08`)** | `PRAC-01`/`02`: 1 Part (Part 5: 10 câu) và nhiều Part (Part 1 + Part 5: 30 câu) -> `totalQuestions` & điểm khớp DB (`exam_type='PRACTICE'`).<br>`PRAC-03`/`04`/`06`: Câu hỏi sai Part, ngoài `topicId`/`levelId`, hoặc không tồn tại (`999999`) -> `400`, 0 dòng DB; bank không đề thi loại trừ câu hỏi thuộc đề ẩn `is_public=FALSE`.<br>`PRAC-05`: Trùng `questionIds` -> khử trùng sạch (`totalQuestions=2`).<br>`PRAC-07`: Nộp trắng thủ công -> `400`; `autoSubmit=true` -> `200` (`0.0` điểm, đủ 10 câu).<br>`PRAC-08`: `POST /api/practice/start` giới hạn 10 câu/Part 1 (20 câu) cấp `practiceToken`, cắt `questionIds` xuống 2 câu khi có token vẫn khóa đúng mẫu số `10` câu. | **PASS** |
| **SPEAKING / WRITING (`SW-01..04`)** | `SW-01`/`02`: Lưu `speaking_submissions` & `writing_submissions` (chuyển `is_draft=FALSE`, gắn `exam_result_id`) và lưu đầy đủ `audio_response_url`, `response_text` vào `user_exam_details`.<br>`SW-03`: Toàn bộ câu S/W có `is_correct IS NULL` trong DB.<br>`SW-04`: Đề hỗn hợp 10 MCQ + 2 Speaking + 2 Writing -> điểm MCQ (`5/10 = 5.0`) hoàn toàn tách bạch khỏi 4 tác vụ S/W; từ chối `400` nếu gửi ID S/W vào `answers`. | **PASS** |

---

## 6. Kết Quả Kiểm Thử Tổng Thể (Sau Edit Cuối Cùng)

### 6.1. Frontend Build
```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\frontend
npm run build
```
- **Kết quả:** Exit code `0`, `vite v6.4.6` transformed **1,623 modules** (`3.46s`) vào `backend/src/main/resources/static/`, giữ nguyên **151** file media trong `static/media/`.

### 6.2. Backend JUnit Suite (So sánh Trước vs Sau)
```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\backend
.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"
```
- **Trước WP-E (WP-C):** `112` tests (25 suites) · `0` failures · `0` errors · `0` skipped.
- **Sau WP-E:** **`115` tests (26 suites) · `0` failures · `0` errors · `0` skipped** (`BUILD SUCCESS`, `53.561 s`, biên dịch `83` main files + `27` test files):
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
  - `WpCSessionAndIdorTest`: 5/5 PASS
  - `WpESecureQuestionScopeTest`: 3/3 PASS *(mới)*

---

## 7. Kiểm Tra Tương Thích Thực Tế

- **Mock Test 01 (219 câu 4 kỹ năng & bản tách LR 200 / SW 19) & Mock Test 02 (LR 200 / SW 19):**
  - Toàn bộ `MockTest01Full4SkillsTest` (5/5) và `MockTestExpansionSplitTest` (2/2) đều PASS trọn vẹn sau chỉnh sửa (gồm Section Listening 100 câu, Speaking 11 task, Writing 8 task, Mock 02 LR 200 câu, Practice 12 câu Part 1 + Part 5, Draft/Resume, và Review chi tiết).
- **FULL_TEST, PRACTICE, Auto-submit, Speaking/Writing, History & Review:** Hoạt động đồng bộ giữa Frontend (`ExamRoomPage.jsx`) và Backend (`PracticeController`, `NopBaiController`, `NopBaiServiceImpl`, `ExamResultController`).

---

## 8. Các Giới Hạn Còn Lại (Thuộc WP Tiếp Theo)

1. **Giới hạn hiện có với lượt `PRACTICE` trực tiếp không qua `/api/practice/start`:** Khi một caller API (như Postman) gọi thẳng `POST /api/exam/submit` với `sectionMode = "PRACTICE"` mà không có `practiceToken` (chỉ có khi khởi tạo từ `/api/practice/start`), hệ thống xác thực chặt mọi `questionIds` thuộc đúng `Part`/`Topic`/`Level`/`limit` hợp lệ của đề, nhưng không có `issuedQuestionIds` trước đó từ `/api/practice/start` để khóa cứng tập con đã cấp trước; đối với luồng Website qua `/api/practice/start`, `practiceToken` đã khóa chặt danh sách câu hỏi được cấp. Ngoài ra `ExamRoomPage` khi khôi phục draft qua `F5` ở URL `?mode=practice` sẽ gọi lại `/api/practice/start` tạo `practiceToken` mới vì `practiceToken` gắn theo `HttpSession` chứ không lưu vào DB (`exam_drafts`) để giữ nguyên schema DB.
2. **Ngoài phạm vi WP-E (sẽ triển khai ở WP-D -> WP-G):**
   - **WP-D:** Chuyển `QuestionDtoMapper` từ `Map` sang Typed DTO (`LearnerQuestionDto`, `QuestionReviewDto`, `AdminQuestionDto`, `LearnerStimulusDto`, `StimulusReviewDto`), ẩn câu hỏi chỉ thuộc đề nháp (`is_public = FALSE`) tại `QuestionController`, và kiểm tra `status = SUBMITTED` khi Review.
   - **WP-E2:** API `/api/stats/me`, `/api/leaderboard` và trang `ProgressPage`.
   - **WP-F & WP-G:** Cấu hình `application-prod.properties`, cookie `Secure`, health check, và regression trên `toeic_web_qa` / trình duyệt.

---

## 9. FULL_TEST Scoring Integrity Clarification

Mục tiêu: làm rõ vì sao trong kiểm thử `WpESecureQuestionScopeTest` (`FULL-01`), Section Listening có **100** câu, Client chỉ gửi **10** `questionIds`, nhưng báo cáo ghi nhận Server chấm đủ **100** câu với `score = 1.0`.

### 9.1. Thang điểm thực tế và nguyên nhân hiểu nhầm (`0–10` vs tỷ lệ `0.0–1.0`)

- Trong [`NopBaiServiceImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java#L317-L329), trường `score` được tính và lưu theo **thang điểm 10 (`0.0 – 10.0`)**:
  ```java
  double score = mcqTotal > 0
          ? Math.round(((double) mcqCorrect / mcqTotal * 10) * 10.0) / 10.0
          : 0.0;
  ```
- Vì nhân hệ số `* 10`, giá trị `score = 1.0` ở `FULL-01` mang nghĩa **1.0 / 10.0 điểm** (tương ứng tỷ lệ đúng `10 / 100 = 0.1` hay **10%**), **không phải** tỷ lệ đúng `1.0` (100%).

### 9.2. Kết quả kiểm tra test thực tế (`FULL-01` và `FULL-08`)

1. **Payload thực tế của `FULL-01`** ([`WpESecureQuestionScopeTest.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/test/java/com/nhom5/toeicbackend/WpESecureQuestionScopeTest.java#L239-L262)):
   - `examId`: `f.mainExamId()` (Section `LISTENING` gồm 100 câu trong DB, toàn bộ `correct_answer = "A"`).
   - `sectionMode`: `"FULL_TEST"`, `skill`: `"LISTENING"`.
   - `questionIds`: **10** ID (`firstTen = f.listeningIds().subList(0, 10)`).
   - `answers`: **10** cặp `{ qid: "A" }` (`toAnswersJson(firstTen, "A")`), **90** câu còn lại không gửi đáp án.
2. **Số câu đúng, sai và bỏ trống khi chấm (`NopBaiServiceImpl.nopBaiFull`):**
   - `NopBaiServiceImpl.resolveScopedQuestions()` ([dòng 558–570](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java#L558-L570)) xác minh 10 ID thuộc kỹ năng `LISTENING`, rồi bỏ qua subset của Client và trả về đủ **100** câu Listening từ DB (`skillScoped`).
   - Duyệt toàn bộ 100 câu (`mcqTotal = 100` tại [dòng 220–250](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java#L220-L250)):
     - **Đúng:** `10` câu (10 câu đầu có `"A"` khớp DB).
     - **Trả lời sai:** `0` câu.
     - **Bỏ trống / chưa trả lời:** `90` câu (với 90 câu không có key trong `dsDapAnDaChon`, `normalizedSelected = ""`, `isCorrect = false`, lưu `selected_option = ""`, `is_correct = 0`, `grading_status = "GRADED"`).
3. **Dữ liệu lưu vào Database (`user_exam_details` và `exam_results`):**
   - `user_exam_details`: lưu đủ **100** bản ghi cho `user_exam_id = full01Id` (khẳng định `assertEquals(100, ...)` trên `user_exam_details` tại dòng `261–262` và `$.details.length() = 100` tại dòng `256`).
   - `exam_results`: ghi nhận `total_questions = 100` (dòng `259–260`), `totalCorrect = 10` (dòng `254`), `score = 1.0` trên thang 10 (`Math.round((10.0 / 100 * 10) * 10.0) / 10.0 = 1.0`, dòng `255`).
4. **Kiểm tra `autoSubmit = true` (`FULL-08`, dòng `379–392`):**
   - Payload gửi `answers: null` và `autoSubmit: true` trên Section `LISTENING` 100 câu.
   - [`NopBaiController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java#L216-L222) cho phép `answers = null` khi `autoSubmit = true` (`Collections.emptyMap()`).
   - Server vẫn chấm đủ **100** câu: **0** đúng, **0** sai, **100** bỏ trống; DB lưu đủ **100** bản ghi `user_exam_details` (`selected_option = ""`, `is_correct = 0`, `grading_status = "GRADED"`), `total_questions = 100`, `totalCorrect = 0`, `score = 0.0`.

### 9.3. Đối chiếu Case A, Case B và `autoSubmit = true` (Section 100 câu)

*(Ghi chú: Theo giới hạn không chỉnh sửa source/test trong đợt xác minh, **Case A** được đối chiếu trực tiếp qua đường đi thực thi của `NopBaiController` và `NopBaiServiceImpl`, **Case B** và **`autoSubmit = true`** được kiểm chứng trực tiếp bằng H2 JUnit `FULL-01` và `FULL-08`.)*

| Kịch bản (Section 100 câu) | `questionIds` gửi | `answers` gửi | Đúng / Sai / Bỏ trống | Mẫu số (`totalQuestions`) | Bản ghi `user_exam_details` | Tỷ lệ đúng (`mcqCorrect / mcqTotal`) | Điểm lưu DB (`score` thang 10) | Kết luận |
|---|---:|---:|---|---:|---:|---:|---:|---|
| **Case A** *(đối chiếu code)* | 10 | 100 đáp án đúng | 100 / 0 / 0 | 100 | 100 (`is_correct = 1`) | **1.0** *(100%)* | **10.0** | Đúng thiết kế *(Controller [L180–248](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java#L180-L248) không cắt `answers` theo `questionIds`; Service [L570](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java#L570) chấm đủ 100)* |
| **Case B** *(`FULL-01` thực tế)* | 10 | 10 đáp án đúng | 10 / 0 / 90 | 100 | 100 *(10 đúng, 90 `is_correct = 0`)* | **0.1** *(10%)* | **1.0** | **PASS** *(H2 JUnit `FULL-01`)* |
| **`autoSubmit = true`** *(`FULL-08` thực tế)* | Không gửi | `null` | 0 / 0 / 100 | 100 | 100 *(100 `selected_option = ""`, `is_correct = 0`)* | **0.0** *(0%)* | **0.0** | **PASS** *(H2 JUnit `FULL-08`)* |

### 9.4. Xác minh tự động trong môi trường QA an toàn (không sửa source code / DB)

- **Lệnh thực thi (H2 In-Memory `jdbc:h2:mem:toeic_test`):**
  ```powershell
  Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\backend
  .\mvnw.cmd test -o "-Daether.syncContext.named.factory=noop"
  ```
- **Kết quả thực tế:** `Tests run: 115, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS` (`48.297 s`), trong đó `WpESecureQuestionScopeTest`: **`Tests run: 3, Failures: 0, Errors: 0, Skipped: 0`** (`0.551 s`).
- **Kết luận cuối cùng:** **PASS** — Toàn vẹn mẫu số chấm điểm `FULL_TEST` được giữ nguyên bằng `100`; giá trị `score = 1.0` ở `FULL-01` phản ánh chính xác **Case B** (10/100 câu đúng = tỷ lệ `0.1` = **1.0/10.0 điểm**), không có lỗi thu nhỏ mẫu số hay bỏ sót câu chưa trả lời.
