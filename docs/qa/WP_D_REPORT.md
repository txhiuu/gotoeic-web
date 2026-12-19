# BÁO CÁO NGHIỆM THU WORK PACKAGE D (WP-D) – TYPED DTO & LEARNER DATA PROTECTION

- **Dự án:** GoToeic – Website ôn luyện TOEIC 4 kỹ năng (`Client–Server`)
- **Phạm vi thực hiện:** Chỉ **WP-D** (dựa trên [`IMPLEMENTATION_AUDIT_BASELINE.md`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/IMPLEMENTATION_AUDIT_BASELINE.md) và kết quả WP-A/WP-B/WP-C/WP-E)
- **Trạng thái:** **HOÀN TẤT IMPLEMENTATION & KIỂM THỬ TỰ ĐỘNG – CHỜ NGHIỆM THU TRƯỚC KHI QUA WP-E2**

---

## 1. Audit Trước Khi Sửa (Giai đoạn A)

Trước khi thay đổi mã nguồn, đã rà soát toàn bộ luồng dữ liệu câu hỏi, stimulus, bài thi và lịch sử trên Backend, Database Seed và Frontend:

- **Backend Controllers & Services đã kiểm tra:**
  - [`QuestionController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/QuestionController.java), [`PracticeController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/PracticeController.java), [`ExamController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/ExamController.java), [`NopBaiController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java), [`ExamResultController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java), [`AdminContentController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/AdminContentController.java), [`AdminExamService.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/AdminExamService.java), [`NopBaiServiceImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java).
- **DTO & DAO đã kiểm tra:**
  - [`QuestionDtoMapper.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dto/QuestionDtoMapper.java), [`QuestionDAO.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAO.java), [`QuestionDAOImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAOImpl.java), [`ExamResultDAOImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dao/ExamResultDAOImpl.java), [`StimulusDAOImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dao/StimulusDAOImpl.java), [`Question.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/model/Question.java), [`Stimulus.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/model/Stimulus.java), [`ExamResult.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/model/ExamResult.java).
- **Frontend & Contract đã kiểm tra:**
  - [`frontend/src/api/index.js`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/api/index.js), [`frontend/src/utils/format.js`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/utils/format.js), [`ExamRoomPage.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/pages/ExamRoomPage.jsx), [`ExamResultPage.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/pages/ExamResultPage.jsx), [`HistoryPage.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/pages/HistoryPage.jsx), [`StimulusCard.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/components/exam/StimulusCard.jsx), [`SpeakingTaskPanel.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/components/exam/SpeakingTaskPanel.jsx), [`WritingTaskPanel.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/components/exam/WritingTaskPanel.jsx), [`AdminQuestionsPage.jsx`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/frontend/src/pages/admin/AdminQuestionsPage.jsx).
- **Endpoint trả dữ liệu câu hỏi/ôn luyện cho học viên trước WP-D (đều dùng `Map<String, Object>`):**
  - `GET /api/questions` & `GET /api/questions/{id}` (`QuestionDtoMapper::toLearnerMap` / `toAdminMap`).
  - `GET /api/exams` & `GET /api/exams/{id}` (`QuestionDtoMapper::toLearnerMap` & `toSafeStimulusMap`).
  - `GET /api/exam/info/{examId}` & `/api/nopbai/layThongTinNopBai/{examId}` (`QuestionDtoMapper::toLearnerMap`).
  - `POST /api/practice/start` (`QuestionDtoMapper::toLearnerMap` & `toSafeStimulusMap`, sử dụng `findPublicBankByFilters` của WP-E khi `examId == null`).
  - `POST /api/exam/submit`, `GET /api/history/{id}`, `GET /api/history/{id}/details` (`QuestionDtoMapper::toReviewMap` & `toReviewStimulusMap`).

---

## 2. Nguyên Nhân và Rủi Ro Phát Hiện

1. **Mapper dạng `Map<String, Object>` thiếu kiểm soát tĩnh (`QuestionDtoMapper`):**
   - Toàn bộ `toLearnerMap()`, `toReviewMap()`, `toAdminMap()`, `toSafeStimulusMap()`, `toReviewStimulusMap()` trả `Map<String, Object>` tự do; riêng `stripDocumentTranslations()` sao chép toàn bộ map từ `documents_json` rồi chỉ gọi `copy.remove("translationVi")`, tiềm ẩn rò rỉ nếu dữ liệu JSON có thêm khóa khác.
2. **Rò rỉ `Sample:` qua trường `optionA` ở nhiệm vụ Speaking/Writing dữ liệu mẫu (`Data_TOEIC_Mau.sql`):**
   - Khi kiểm tra trực tiếp [`Data_TOEIC_Mau.sql`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/database/seed/Data_TOEIC_Mau.sql#L686-L860), các câu Speaking/Writing lưu chuỗi `'Sample: ...'` trong cột `option_a`, `'Time: ...'` trong `option_b`, `'Requirements: ...'` trong `option_c`. Trước WP-D, `toLearnerMap()` trả nguyên `optionA` cho học viên trước khi nộp bài -> làm lộ bài mẫu tham khảo.
3. **Lộ câu hỏi thuộc đề nháp/đề ẩn (`is_public = FALSE`) tại `QuestionController`:**
   - `GET /api/questions` (nhánh non-Admin) gọi `questionDAO.findByFilters()` / `getAllQuestions()`, và `GET /api/questions/{id}` gọi thẳng `questionDAO.getQuestionById(id)` mà không kiểm tra `is_public`, khiến Guest/Student có thể truy vấn trực tiếp câu hỏi chỉ thuộc đề nháp ẩn.
   - Ngoài ra, khi một câu hỏi được gắn đồng thời vào đề nháp và đề công khai, subquery `SELECT MIN(eq.exam_id)` trước đó có thể trả về `examId` của đề nháp thay vì đề công khai.
4. **Thiếu Review Gate kiểm tra `exam_results.status = 'SUBMITTED'` tại `ExamResultController`:**
   - `buildHistoryDetailResponse()` (phục vụ cả `GET /api/history/{id}/details` lẫn `GET /api/history/{id}`) chỉ kiểm tra Session và `userId` sở hữu, **chưa kiểm tra `r.getStatus()` phải bằng `'SUBMITTED'`**. Nếu tồn tại bản ghi `exam_results` ở trạng thái `IN_PROGRESS`, chủ sở hữu vẫn đọc được toàn bộ `correctAnswers`, `explanations`, `reviewQuestions` và `reviewStimuli`.
   - `NopBaiServiceImpl.buildResponseFromExistingResult(existing)` cũng chưa tự kiểm tra `SUBMITTED`.

---

## 3. Danh Sách File Đã Tạo / Sửa

| Thao tác | File | Mô tả thay đổi |
|---|---|---|
| **Tạo** | `backend/src/main/java/com/nhom5/toeicbackend/dto/LearnerDocumentDto.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/ReviewDocumentDto.java` | Tách biệt document lồng trong passage/stimulus: Learner chỉ có `docType`, `title`, `header`, `body`, `content`; Review/Admin mới có `translationVi`. |
| **Tạo** | `backend/src/main/java/com/nhom5/toeicbackend/dto/LearnerStimulusDto.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/ReviewStimulusDto.java` | Tách biệt Stimulus: Learner chỉ có thông tin ngữ cảnh & media hiển thị, không khai báo `transcriptEn`, `transcriptVi`, `translationVi`. |
| **Tạo** | `backend/src/main/java/com/nhom5/toeicbackend/dto/LearnerQuestionDto.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/ReviewQuestionDto.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/AdminQuestionDto.java` | Ba Typed DTO độc lập cho Learner (trước nộp), Review (sau `SUBMITTED`), và Admin (quản trị đầy đủ). |
| **Tạo** | `backend/src/main/java/com/nhom5/toeicbackend/dto/ExamSummaryDto.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/ExamDetailResponse.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/ExamInfoResponse.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/PracticeStartResponse.java`<br>`backend/src/main/java/com/nhom5/toeicbackend/dto/HistorySummaryDto.java` | Chuẩn hóa response Typed DTO thay cho `Map<String, Object>` tại các API công khai của học viên. |
| **Sửa** | [`QuestionDtoMapper.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dto/QuestionDtoMapper.java) | Chuyển sang `toLearnerDto`, `toReviewDto`, `toAdminDto`, `toAdminDetailDto`, `toLearnerStimulusDto`, `toReviewStimulusDto`, whitelist `LearnerDocumentDto`, xóa `optionA..D` cho `SPEAKING`/`WRITING` (giữ `timeNote`/`keywords`), ẩn `passageText` khi `hideContentDuringTest = true`. |
| **Sửa** | [`QuestionDAO.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAO.java)<br>[`QuestionDAOImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/dao/QuestionDAOImpl.java) | Bổ sung `findPublicBankByFilters(part, topicId, levelId)` (tái sử dụng rule WP-E: cho phép câu độc lập hoặc có gắn ít nhất 1 đề `is_public = TRUE`), `findPublicQuestionById(id)`, và chỉ trả `MIN(ep.exam_id)` của đề công khai. |
| **Sửa** | [`QuestionController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/QuestionController.java) | Dùng `findPublicBankByFilters`/`findPublicQuestionById` + `toLearnerDto` cho Guest/Student (`404` nếu câu chỉ thuộc đề nháp); giữ `AdminQuestionDto` cho Admin. |
| **Sửa** | [`ExamController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/ExamController.java)<br>[`PracticeController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/PracticeController.java)<br>[`AdminContentController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/AdminContentController.java)<br>[`AdminExamService.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/AdminExamService.java) | Chuyển sang Typed DTO (`ExamSummaryDto`, `ExamDetailResponse`, `PracticeStartResponse`, `AdminQuestionDto`, `LearnerStimulusDto`), bảo toàn logic `practiceToken` WP-E; bổ sung Swagger `@ApiResponse`. |
| **Sửa** | [`NopBaiService.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiService.java)<br>[`NopBaiServiceImpl.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/service/NopBaiServiceImpl.java)<br>[`NopBaiController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java) | Trả `ExamInfoResponse` (`LearnerQuestionDto`) cho `/api/exam/info/{id}`; dùng `ReviewQuestionDto` & `ReviewStimulusDto` sau khi nộp bài; chặn `buildResponseFromExistingResult` nếu `status != 'SUBMITTED'`. |
| **Sửa** | [`ExamResultController.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java) | Áp dụng Review Gate đầy đủ trên cả `GET /api/history/{id}/details` và `GET /api/history/{id}` (Session -> tồn tại -> đúng `userId` -> `status = 'SUBMITTED'`), dùng `HistorySummaryDto`. |
| **Sửa** | [`docs/api/openapi.json`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/api/openapi.json)<br>`backend/src/main/resources/static/` | Đồng bộ đặc tả OpenAPI 3 mới nhất (`113,530` bytes) qua `SwaggerDocTest -DsyncOpenApiDocs=true` và build lại Frontend production (`npm run build`). |
| **Tạo** | [`WpDTypedDtoAndLearnerProtectionTest.java`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/test/java/com/nhom5/toeicbackend/WpDTypedDtoAndLearnerProtectionTest.java) | Bộ kiểm thử tự động WP-D (`DTO-01` đến `DTO-09`). |
| **Tạo** | [`docs/qa/WP_D_REPORT.md`](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/WP_D_REPORT.md) | Báo cáo nghiệm thu WP-D này. |

*(Không sửa file `.env`, `pom.xml`, `schema.sql`, dữ liệu `toeic_web_db` hay xóa bất kỳ tệp media nào.)*

---

## 4. Thiết Kế Typed DTO và Quy Tắc Phân Tách Learner / Review / Admin

| Góc nhìn | DTO sử dụng | Trường được phép trả về | Trường bị loại bỏ hoàn toàn khỏi class & JSON |
|---|---|---|---|
| **Learner (trước khi nộp bài)** | `LearnerQuestionDto`<br>`LearnerStimulusDto`<br>`LearnerDocumentDto` | `id`, `examId` (chỉ đề public), `questionCode`, `content` (ẩn câu Part 1–2 nếu cấu hình), `optionA..D` (chỉ MCQ, masked với Part 1–2, `null` với Speaking/Writing), `part`, `partId`, `questionType`, `stimulus*`, `taskNumber`, `prepSeconds`, `responseSeconds`, `playLimit`, `hide*`, `passageText` (ẩn nếu `hideContentDuringTest`), `documents` (`LearnerDocumentDto`), `timeNote`, `keywords`, `audioUrl`, `imageUrl`, `topicId`, `levelId`. | `correctAnswer`, `correct_answer`, `explanation`, `explanationDetail`, `transcriptEn`, `transcriptVi`, `translationVi`, `stimulusTranslationVi`, `sampleAnswer`, `rubric`, `documents[].translationVi`, `own*`, thông tin chấm điểm. |
| **Review (chỉ khi `SUBMITTED`)** | `ReviewQuestionDto`<br>`ReviewStimulusDto`<br>`ReviewDocumentDto` | Toàn bộ thông tin câu hỏi & stimulus + `correctAnswer`, `explanation`, `explanationDetail`, `transcriptEn`, `transcriptVi`, `translationVi`, `stimulusTranslationVi`, `sampleAnswer`, `rubric`, `documents[].translationVi`. | Không dùng chung với API làm bài; chỉ tạo sau `POST /api/exam/submit` hoặc khi qua Review Gate `GET /api/history/{id}[/details]`. |
| **Admin (quản trị viên)** | `AdminQuestionDto`<br>`ReviewDocumentDto` | Toàn bộ dữ liệu câu hỏi cho biên soạn + tùy chọn chi tiết (`@JsonInclude(NON_NULL)`): `skill`, `topicName`, `levelName`, `ownPassageText`, `ownAudioUrl`, `ownImageUrl`, `ownTranscriptEn`, `ownTranscriptVi`, `linkedExams`, `linkedExamCount`, `hasExamResults`. | Bị khóa chặt bởi `AdminInterceptor` (`/api/admin/**`) và kiểm tra DB `SessionAuthService.isAdmin(request)` tại `QuestionController`. |

---

## 5. Danh Sách API Đã Được Bảo Vệ

- `GET /api/questions` và `GET /api/questions/{id}`: Phân tách rõ Admin (`AdminQuestionDto`) vs Guest/Student (`LearnerQuestionDto` + lọc `is_public = TRUE` / standalone).
- `GET /api/exams` (`List<ExamSummaryDto>`) và `GET /api/exams/{id}` (`ExamDetailResponse` chứa `LearnerQuestionDto` & `LearnerStimulusDto`): Chỉ trả đề `is_public = TRUE`.
- `GET /api/exam/info/{examId}` và `GET /api/nopbai/layThongTinNopBai/{examId}` (`ExamInfoResponse`): Chỉ trả đề `is_public = TRUE` và `LearnerQuestionDto`.
- `POST /api/practice/start` (`PracticeStartResponse`): Giữ nguyên `findPublicBankByFilters` + `practiceToken` WP-E, map toàn bộ sang `LearnerQuestionDto` & `LearnerStimulusDto`.
- `POST /api/exam/submit` / `POST /api/nopbai/nopBai`: Chỉ trả `ReviewQuestionDto` & `ReviewStimulusDto` sau khi Server chấm xong và lưu `status = 'SUBMITTED'`.
- `GET /api/history/{id}/details` và `GET /api/history/{id}`: Enforce đủ 4 lớp kiểm tra **Session -> Tồn tại -> Chủ sở hữu (`userId`) -> `status = 'SUBMITTED'`**.
- `GET /api/admin/questions`, `GET /api/admin/questions/{id}`, `GET /api/admin/exams/{id}/preview`, `POST/PUT /api/questions`: Giữ nguyên quyền Admin và trả Typed DTO tương ứng.

---

## 6. Kết Quả Kiểm Tra Hidden Draft & Review Gate

- **Hidden Draft Protection (`QuestionDAOImpl` + `QuestionController` + `PracticeController`):**
  - Câu hỏi **chỉ gắn đề nháp** (`is_public = FALSE`): bị loại khỏi `GET /api/questions` (có lọc lẫn không lọc), trả `404` ở `GET /api/questions/{id}`, và bị loại khỏi `POST /api/practice/start` (`examId == null`).
  - Câu hỏi **độc lập** (`exams_questions` trống): vẫn xuất hiện đầy đủ ở Question Bank công khai và Practice.
  - Câu hỏi **gắn đồng thời đề nháp & đề công khai**: vẫn được giữ lại cho học viên và trường `examId` trả về ưu tiên ID đề công khai (`MIN(ep.exam_id) WHERE ep.is_public = TRUE`), không lộ ID đề nháp.
  - Admin truy cập `/api/questions/{id}` và `/api/admin/questions/{id}` vẫn xem/sửa được câu hỏi nháp bình thường.
- **Review Gate (`ExamResultController` + `NopBaiServiceImpl`):**
  - Trình tự kiểm tra trên cả `/api/history/{id}/details` và `/api/history/{id}`: Session hợp lệ (`401`) -> Tồn tại bản ghi (`404`) -> Khớp `userId` sở hữu (`403` trước khi đọc `status`) -> `exam_results.status = 'SUBMITTED'` (`403` nếu `IN_PROGRESS` / khác `'SUBMITTED'`).
  - `NopBaiServiceImpl.buildResponseFromExistingResult` cũng từ chối trực tiếp bằng `IllegalStateException` nếu nhận `ExamResult` không ở trạng thái `SUBMITTED`.

---

## 7. Kết Quả Từng Nhóm Test Mới (`WpDTypedDtoAndLearnerProtectionTest`)

| Nhóm Test | Kịch bản đã xác minh | Kết quả |
|---|---|---|
| **DTO-01 – Learner Question Response** | Gọi `GET /api/exams/{id}`, `GET /api/exam/info/{id}`, `GET /api/questions/{id}`; kiểm tra đệ quy toàn bộ JSON tree không chứa `correctAnswer`, `explanation`, `explanationDetail`, `transcript*`, `translationVi`, `sampleAnswer`, `rubric` ở bất kỳ cấp nào. | **PASS** |
| **DTO-02 – Nested Stimulus** | Kiểm tra `stimuli[]` giữ nguyên `audioUrl`, `contentText`, `documents[].docType/title/header/body`, đồng thời loại bỏ hoàn toàn `transcriptEn`, `transcriptVi`, `translationVi`, `documents[].translationVi`. | **PASS** |
| **DTO-03 – Question Types (4 kỹ năng)** | Kiểm tra riêng Listening (Part 2 masked + Part 3 audio group), Reading (Part 7 docs), Speaking (`prepSeconds`/`responseSeconds`/`keywords` giữ nguyên, `optionA` null chặn `Sample:` legacy), Writing (`timeNote`/`keywords` giữ nguyên, `optionA` null chặn `Sample:` legacy). | **PASS** |
| **DTO-04 – Review After Submission** | Nộp bài tạo bản ghi `SUBMITTED`; gọi `GET /api/history/{id}/details` và `GET /api/history/{id}` trả đủ `correctAnswers`, `reviewQuestions`, `reviewStimuli`, `documents[].translationVi`, transcript, sample & rubric khớp DB. | **PASS** |
| **DTO-05 – Review Before Submission** | Bản ghi `exam_results` với `status = 'IN_PROGRESS'` của chính Student A bị từ chối `403` ở cả `/details` và `/{id}`, không trả bất kỳ khóa đáp án/giải thích nào; Guest bị `401`. | **PASS** |
| **DTO-06 – Review IDOR** | Student B gọi `/api/history/{id}/details`, `/api/history/{id}`, `?userId=2` đều nhận `403`, không phân biệt trạng thái `SUBMITTED`/`IN_PROGRESS` của Student A; số dòng DB không đổi. | **PASS** |
| **DTO-07 – Hidden Draft Questions** | `GET /api/questions` (không lọc & có lọc) và `GET /api/questions/{id}` loại câu draft-only (`404`), giữ câu shared (với `examId` public) & câu standalone; chặn đề nháp `404` ở `/api/exams/{id}` & `/api/exam/info/{id}`; Admin vẫn đọc được câu draft. | **PASS** |
| **DTO-08 – Practice Start** | `POST /api/practice/start` khi `examId == null` không trả câu draft-only, giữ bộ lọc Part/Topic/Level/limit; `examId` nháp trả `404`; `examId` public giữ nguyên `practiceToken` & nộp bài WP-E thành công. | **PASS** |
| **DTO-09 – API Contract & OpenAPI** | Xác nhận `/v3/api-docs` chứa đầy đủ schema Typed DTO tách biệt (`LearnerQuestionDto`, `LearnerStimulusDto`, `LearnerDocumentDto`, `AdminQuestionDto`, `ReviewQuestionDto`, `ReviewStimulusDto`, `ExamDetailResponse`, `ExamSummaryDto`, `ExamInfoResponse`, `PracticeStartResponse`, `HistorySummaryDto`) và đã đồng bộ `docs/api/openapi.json`. | **PASS** |

---

## 8. Kết Quả Frontend Build

```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\frontend
npm run build
```

- **Kết quả thực tế:** Exit code `0`, `vite v6.4.6` transformed **1,623 modules** (`3.94s`) vào `backend/src/main/resources/static/`, giữ nguyên toàn bộ **151** file media trong `backend/src/main/resources/static/media/`.

---

## 9. Kết Quả Backend Clean Test (H2 In-Memory `jdbc:h2:mem:toeic_test`)

```powershell
Set-Location d:\BTL_WebJava\KTra1\gotoeic-web\backend
.\mvnw.cmd clean test "-DsyncOpenApiDocs=true" -o "-Daether.syncContext.named.factory=noop"
```

- **Tổng kết:** **`Tests run: 119, Failures: 0, Errors: 0, Skipped: 0`** (`BUILD SUCCESS`, `57.397 s`, biên dịch `95` main files + `28` test files).
- **So sánh trước vs sau:** Từ `115` tests (`26` suites) ở WP-E tăng lên **`119` tests (`27` suites)**, toàn bộ suite cũ (gồm Mock Test 01, Mock Test 02 Split LR/SW, WP-B, WP-C, WP-E, WP-6.3/6.4, WP-7) tiếp tục xanh 100%:
  - `AdminCrudTest`: 3/3 PASS (`6.886 s`)
  - `BackendTest`: 10/10 PASS (`1.072 s`)
  - `DangNhapTest`: 3/3 PASS (`2.157 s`)
  - `ExamResultControllerTest`: 5/5 PASS (`0.936 s`)
  - `LoginTest`: 2/2 PASS (`0.188 s`)
  - `LuongNghiepVuTest`: 3/3 PASS (`0.583 s`)
  - `MockTest01Full4SkillsTest`: 5/5 PASS (`5.487 s`)
  - `MockTestExpansionSplitTest`: 2/2 PASS (`1.198 s`)
  - `NopBaiApiTest`: 3/3 PASS (`0.830 s`)
  - `NopBaiTest`: 2/2 PASS (`0.014 s`)
  - `SpaRoutingTest`: 2/2 PASS (`0.036 s`)
  - `SwaggerDocTest`: 1/1 PASS (`1.049 s`)
  - `ToeicBackendApplicationTests`: 4/4 PASS (`0.239 s`)
  - `Wp2SecurityAndExamTest`: 9/9 PASS (`1.318 s`)
  - `Wp3DatabaseAndDatasetTest`: 6/6 PASS (`0.543 s`)
  - `Wp4AccountProfileTest`: 6/6 PASS (`2.094 s`)
  - `Wp4aCsrfSecurityTest`: 6/6 PASS (`1.030 s`)
  - `Wp4bSmtpIntegrationTest`: 5/5 PASS (`3.368 s`)
  - `Wp61AdminDashboardAuthTest`: 5/5 PASS (`0.643 s`)
  - `Wp62UserManagementTest`: 5/5 PASS (`1.348 s`)
  - `Wp63QuestionBankManagementTest`: 4/4 PASS (`1.316 s`)
  - `Wp64ExamManagementTest`: 3/3 PASS (`1.189 s`)
  - `Wp7AnalyticsImportExportTest`: 8/8 PASS (`5.735 s`)
  - `WpBSecureSubmissionTest`: 5/5 PASS (`0.865 s`)
  - `WpCSessionAndIdorTest`: 5/5 PASS (`4.289 s`)
  - **`WpDTypedDtoAndLearnerProtectionTest` *(mới)*:** **4/4 PASS (`1.017 s`)**
  - `WpESecureQuestionScopeTest`: 3/3 PASS (`1.354 s`)

---

## 10. Các Giới Hạn Còn Lại & Kế Hoạch Tiếp Theo (WP-E2, WP-F, WP-G)

1. **Giới hạn hiện có ngoài phạm vi WP-D:**
   - Trong `NopBaiServiceImpl.buildRichSubmitResponse()`, lớp vỏ response ngoài cùng của `POST /api/exam/submit` và `GET /api/history/{id}/details` vẫn giữ dạng `Map<String, Object>` (trong khi `reviewQuestions`, `reviewStimuli`, `result` và toàn bộ các endpoint công khai cho học viên `/api/exams*`, `/api/questions*`, `/api/practice/start`, `/api/exam/info/*` đã sử dụng Typed DTO) để bảo đảm tương thích ngược nguyên vẹn giữa merge response nộp bài và lịch sử chi tiết.
   - `AdminContentController.getQuestionsPagedForAdmin()` vẫn dùng truy vấn tổng hợp riêng cho bảng Admin (`/api/admin/questions/paged`) do đã tách biệt qua `AdminInterceptor`.
   - Kiểm thử tự động chạy trên H2 PostgreSQL Mode; chưa chạy trực tiếp trên PostgreSQL QA (`toeic_web_qa`) hay trình duyệt thực tế ở bước này.
2. **Các gói công việc tiếp theo (dừng chờ nghiệm thu WP-D trước khi bắt đầu):**
   - **WP-E2:** Triển khai API thống kê cá nhân (`GET /api/stats/me`), bảng xếp hạng (`GET /api/leaderboard`) và nâng cấp `ProgressPage.jsx`.
   - **WP-F:** Cấu hình `application-prod.properties`, cookie `Secure` theo môi trường HTTPS, CORS domain cụ thể, Health Check endpoint và tài liệu Production Readiness.
   - **WP-G:** Regression tổng thể trên `toeic_web_qa` (PostgreSQL 18), Chrome/Edge browser E2E cho Guest/Student/Admin và báo cáo nghiệm thu cuối cùng.
