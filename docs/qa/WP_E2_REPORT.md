# BÁO CÁO NGHIỆM THU WP-E2 – STUDENT STATISTICS & LEADERBOARD

**Dự án:** GoToeic – Website ôn luyện & thi thử TOEIC 4 kỹ năng  
**Trạng thái:** ĐÃ HOÀN THÀNH PHẠM VI WP-E2 – CHỜ NGHIỆM THU (DỪNG TRƯỚC WP-F / WP-G)

---

## 1. Audit ban đầu (Phase A)

| Hạng mục kiểm tra | Hiện trạng trước WP-E2 | Ghi chú triển khai WP-E2 |
|---|---|---|
| **1. Tính năng thống kê hiện có** | Hệ thống đã có thống kê/phân tích dành riêng cho Admin (`ThongKeController`, `AdminAnalyticsController`, `AdminAnalyticsService`, `AnalyticsCharts.jsx`), nhưng chưa có module thống kê cá nhân từ Backend hay bảng xếp hạng cho học viên. | Không trùng lặp API Admin; xây dựng riêng bộ endpoint dành cho học viên và bảng xếp hạng công khai. |
| **2. API đã tồn tại** | - `GET /api/admin/statistics`<br>- `GET /api/admin/analytics/{summary,questions,exams,performance}`<br>- `GET /api/history`, `GET /api/history/{id}/details` | Bổ sung mới `GET /api/stats/me` và `GET /api/leaderboard` trên `StudentStatsController`. Giữ nguyên toàn bộ API WP-B/C/D/E. |
| **3. Phần đang tính ở Frontend** | `ProgressPage.jsx` gọi `historyApi.getMine()` rồi tự tính trên trình duyệt (`totalAttempts`, `bestScore`, `avgScore`, `swAttemptsCount`), không có lọc theo kỳ, không có biểu đồ, không phân tích Part và chưa có bảng xếp hạng. | Chuyển 100% logic tổng hợp về Backend (`GET /api/stats/me`); `ProgressPage.jsx` chỉ hiển thị dữ liệu từ API và biểu đồ Chart.js thật. |
| **4. Trường DB sử dụng** | - `exam_results`: `user_id`, `exam_id`, `score`, `total_correct`, `total_questions`, `submitted_at`, `exam_type`, `status`, `section_mode`, `skill`, `correct_listening`, `total_listening`, `correct_reading`, `total_reading`, `listening_toeic_score`, `reading_toeic_score`<br>- `user_exam_details`: `selected_option`, `is_correct`, `questions_id`, `user_exam_id`, `response_text`, `audio_response_url`, `question_type`, `grading_status`<br>- `questions` + `parts` + `exams` + `users` (`id`, `full_name`, `role`, `is_active`) | Không thay đổi schema SQL hay tạo thêm bảng. Tương thích đồng thời H2 PostgreSQL Mode và PostgreSQL 18. |
| **5. Giới hạn dữ liệu** | - `users` không có cột `avatar_url` và số điện thoại.<br>- Dữ liệu Speaking/Writing lưu `is_correct = NULL` (tự đánh giá), không có điểm tự động.<br>- `exam_results.total_questions` của bài trộn có thể gồm cả nhiệm vụ S/W; `exam_results.score` thang 10 nên không so sánh trực tiếp giữa Practice ngắn và Mock L&R. | Loại `is_correct IS NULL` và `SPEAKING/WRITING` khỏi mọi phép tính MCQ; tách riêng thống kê hoạt động S/W (`SELF_EVALUATION`). |
| **6. Chính sách xếp hạng đề xuất** | Cấu trúc đề có `MOCK` `FULL_TEST` và `PRACTICE`, kèm Speaking/Writing tự đánh giá và các lượt cũ trong `data.sql` không có điểm L&R chuẩn. | Chọn tiêu chí công bằng nhất: `MOCK` + `FULL_TEST` + `SUBMITTED` + có đủ `listening_toeic_score` & `reading_toeic_score` (`total_listening > 0` và `total_reading > 0`). |

---

## 2. Các API có sẵn và API mới

### API có sẵn được tái sử dụng / giữ nguyên
- `GET /api/history`, `GET /api/history/{id}/details` (`ExamResultController`): giữ nguyên cho `HistoryPage` và màn hình xem lại `ExamResultPage`.
- `GET /api/admin/statistics`, `/api/admin/analytics/*` (`ThongKeController`, `AdminAnalyticsController`): giữ nguyên cho Admin Console.
- `SessionAuthService` (`resolveActiveSessionUserId`, `validateSession`): tái sử dụng để kiểm tra phiên `HttpSession`, trạng thái `users.is_active` và `users.role` từ Database.

### API mới trong WP-E2 (`StudentStatsController`)
1. **`GET /api/stats/me?period={7d|30d|all}`**
   - Yêu cầu phiên hợp lệ (`401 Unauthorized` nếu chưa đăng nhập hoặc tài khoản bị khóa/thu hồi phiên theo WP-C).
   - Lấy `userId` duy nhất từ `SessionAuthService.resolveActiveSessionUserId(request)`. Nếu client truyền `?userId=` khác với chủ phiên, trả về `403 Forbidden`.
   - Validate tham số `period` (`7d`, `30d`, `all`, mặc định `all`); giá trị không hợp lệ trả `400 Bad Request`.
2. **`GET /api/leaderboard?limit={1..50}`**
   - Truy cập công khai cho Guest và Student (chỉ chứa tên hiển thị và thành tích thi thử công khai, tuyệt đối không chứa PII).
   - Mặc định `limit = 10`, validate `1 <= limit <= 50` (`400 Bad Request` nếu ngoài phạm vi).
   - Nếu người gọi đang đăng nhập hợp lệ, đánh dấu `currentUser = true` tại đúng dòng của người đó từ phía Server mà không trả ra `userId`.

---

## 3. Thiết kế và công thức tính thống kê

Mọi truy vấn đều lọc cứng `UPPER(COALESCE(er.status, '')) = 'SUBMITTED'` và múi giờ chuẩn **`Asia/Ho_Chi_Minh`** (`STATS_ZONE`).

1. **Tổng quan MCQ (`overview`):**
   - Tổng hợp trực tiếp từ `user_exam_details` nối `exam_results` (`LEFT JOIN questions`, `LEFT JOIN parts`), chỉ đếm dòng có `ued.is_correct IS NOT NULL` và `UPPER(COALESCE(ued.question_type, q.question_type, 'MCQ')) NOT IN ('SPEAKING', 'WRITING')`.
   - `mcqAccuracyPercent = round1(totalMcqCorrect / totalMcqQuestions * 100.0)` (trả `null` khi `totalMcqQuestions == 0`).
   - `averageMcqScore10`: chỉ tính trung bình `er.score` trên các lượt có câu MCQ đã chấm (`mcqAttemptsCount > 0`), tránh để bài Speaking/Writing (`score = 0.0`) làm sai lệch điểm TB trắc nghiệm.
   - `bestToeicLrScore` & `latestToeicLrScore`: chỉ tính trên các bài `MOCK` `FULL_TEST` không phải S/W thuần và có đủ `listening_toeic_score`, `reading_toeic_score` (`total_listening > 0` và `total_reading > 0`).
2. **Thống kê tách riêng theo kỹ năng:**
   - **Listening (`Part 1`–`Part 4`) & Reading (`Part 5`–`Part 7`):** mỗi kỹ năng tính độc lập `answeredQuestions`, `correctQuestions`, `accuracyPercent`, `averageToeicScore` (`/495`) và `bestToeicScore` (`/495`), không trộn mẫu số giữa hai kỹ năng.
   - **Speaking & Writing (`speakingWriting`):** chỉ thống kê số lượt có nhiệm vụ S/W đã nộp và tỷ lệ nhiệm vụ hoàn thành (`speakingTasksCompleted / speakingTasksTotal`, `writingTasksCompleted / writingTasksTotal`) với `evaluationMode = "SELF_EVALUATION"`, tuyệt đối không gán điểm MCQ hay điểm AI giả.
3. **Thống kê theo Part & Part yếu nhất (`parts`, `weakestPart`):**
   - Chuẩn hóa mã Part về `Part 1`–`Part 7` (kể cả câu hỏi kế thừa `q.part` hoặc liên kết `parts.id`), tính tỷ lệ chính xác theo từng Part có câu MCQ đã chấm.
   - Chỉ xác định `weakestPart` đối với các Part có tối thiểu **`2` câu trắc nghiệm đã chấm** (`MIN_PART_QUESTIONS_FOR_WEAKEST = 2`) và tỷ lệ đúng `< 100%`. Nếu chưa đủ dữ liệu hoặc toàn bộ đều 100%, `weakestPart` trả `null` kèm giải thích trung thực trong `weakestPartNote`.
4. **Xu hướng theo thời gian (`trends`):**
   - Gom nhóm theo ngày `submitted_at` tại `Asia/Ho_Chi_Minh`, sắp xếp tăng dần theo ngày thực tế có bài nộp (trả `[]` khi không có dữ liệu, không tạo điểm giả).
   - Mốc cắt kỳ: `7d` = từ `today.minusDays(6)` `00:00:00`, `30d` = từ `today.minusDays(29)` `00:00:00`, `all` = toàn bộ lịch sử đã nộp.

---

## 4. Chính sách xếp hạng và lý do lựa chọn (`MOCK_FULL_TEST_LR_TOEIC`)

1. **Điều kiện hợp lệ (`ELIGIBLE_LEADERBOARD_WHERE`):**
   - Tài khoản thuộc vai trò `STUDENT` (`UPPER(COALESCE(u.role, '')) = 'STUDENT'`) và đang hoạt động (`u.is_active = TRUE`), loại trừ `ADMIN` và tài khoản bị khóa.
   - Lượt làm bài có `status = 'SUBMITTED'`, `exam_type = 'MOCK'`, `section_mode = 'FULL_TEST'`, `skill NOT IN ('SPEAKING', 'WRITING')`.
   - Có đủ điểm quy đổi TOEIC hai kỹ năng `listening_toeic_score IS NOT NULL`, `reading_toeic_score IS NOT NULL`, với `total_listening > 0` và `total_reading > 0`.
2. **Lý do lựa chọn:**
   - Bài `PRACTICE` có thể chỉ gồm vài câu ngắn thuộc 1 Part nên dễ đạt `10/10` (`100%`), không công bằng khi đứng chung với bài `FULL_TEST`.
   - Các dòng dữ liệu cũ hoặc bài S/W tự đánh giá không có thang điểm TOEIC 990 tương đương nên phải loại khỏi bảng xếp hạng chuẩn.
   - Mỗi học viên chỉ xuất hiện **1 lần duy nhất** bằng thành tích tốt nhất trong DB (`ROW_NUMBER() OVER (PARTITION BY u.id ORDER BY ...)`).
3. **Quy tắc phá hòa (Tie-breaker) hoàn toàn từ Database:**
   1. Tổng điểm TOEIC Listening & Reading (`listening_toeic_score + reading_toeic_score`) cao hơn.
   2. Tỷ lệ chính xác L&R (`(correct_listening + correct_reading) / (total_listening + total_reading)`) cao hơn.
   3. Số câu L&R trả lời đúng nhiều hơn.
   4. Thời điểm hoàn thành đạt thành tích (`submitted_at` ASC, sau đó `er.id` ASC) sớm hơn.
4. **Bảo mật thông tin cá nhân (Privacy):**
   - Chỉ trả `rank`, `displayName` (`users.full_name`), `toeicScore`, `listeningToeicScore`, `readingToeicScore`, `totalCorrect`, `totalQuestions`, `accuracyPercent`, `examTitle`, `achievedAt`, `currentUser`.
   - Không trả `email`, `phone`, `password`, `resetToken`, `role` hay `userId`.

---

## 5. Danh sách Typed DTO đã triển khai (`com.nhom5.toeicbackend.dto`)

| DTO (`record`) | Mục đích |
|---|---|
| `StudentStatsDto` | Response tổng hợp của `GET /api/stats/me` (`period`, `timezone`, `overview`, `listening`, `reading`, `speakingWriting`, `parts`, `weakestPart`, `weakestPartNote`, `trends`, `recentAttempts`) |
| `StudentOverviewStatsDto` | Các chỉ số tổng quan MCQ, lượt nộp, TOEIC L&R tốt nhất/gần nhất, thời điểm nộp gần nhất |
| `SkillStatsDto` | Thống kê tách riêng cho `LISTENING` và `READING` |
| `SpeakingWritingStatsDto` | Số lượt và số nhiệm vụ S/W đã nộp ở chế độ `SELF_EVALUATION` |
| `PartStatsDto` | Chi tiết số câu đúng/tổng và tỷ lệ chính xác theo Part (`Part 1`–`Part 7`) |
| `TrendPointDto` | Điểm dữ liệu xu hướng theo ngày (`accuracyPercent`, `averageScore10`, `averageToeicLrScore`) |
| `StudentRecentAttemptDto` | Tóm tắt tối đa 5 lượt làm bài gần đây để điều hướng tới `/result?resultId=...` |
| `LeaderboardResponseDto` | Response tổng hợp của `GET /api/leaderboard` (`limit`, `totalRankedStudents`, chính sách & danh sách hạng) |
| `LeaderboardEntryDto` | Thông tin công khai tối thiểu từng học viên trên bảng xếp hạng (không PII, không `userId`) |
| `ApiMessageDto` | Thông điệp lỗi có cấu trúc (`400`/`401`/`403`) thay cho `Map<String, Object>` |

---

## 6. Danh sách file đã sửa / tạo

### Backend (Java / Spring Boot)
- **Tạo mới DTO:** `ApiMessageDto.java`, `StudentOverviewStatsDto.java`, `SkillStatsDto.java`, `PartStatsDto.java`, `SpeakingWritingStatsDto.java`, `TrendPointDto.java`, `StudentRecentAttemptDto.java`, `StudentStatsDto.java`, `LeaderboardEntryDto.java`, `LeaderboardResponseDto.java` trong `backend/src/main/java/com/nhom5/toeicbackend/dto/`.
- **Tạo mới Service & Controller:**
  - `backend/src/main/java/com/nhom5/toeicbackend/service/StudentStatsService.java`
  - `backend/src/main/java/com/nhom5/toeicbackend/controller/StudentStatsController.java`
- **Cập nhật SPA Route:**
  - `backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java` (thêm `/leaderboard` vào danh sách forward về `/index.html`)
- **Tạo / Cập nhật Test & Tài liệu OpenAPI:**
  - `backend/src/test/java/com/nhom5/toeicbackend/WpE2StudentStatsLeaderboardTest.java` (mới)
  - `backend/src/test/java/com/nhom5/toeicbackend/SpaRoutingTest.java` (bổ sung kiểm tra `/leaderboard`)
  - `docs/api/openapi.json` (đồng bộ qua `-DsyncOpenApiDocs=true`)

### Frontend (React 18 / Vite / Tailwind CSS)
- **Cập nhật:**
  - `frontend/src/api/index.js` (bổ sung `statsApi.getMe` và `statsApi.getLeaderboard`)
  - `frontend/src/pages/ProgressPage.jsx` (sử dụng `statsApi.getMe`, bỏ tự tính trên client, bổ sung lọc kỳ, biểu đồ, phân tích Part và nhúng bảng xếp hạng)
  - `frontend/src/App.jsx` (thêm route công khai `/leaderboard`)
  - `frontend/src/components/layouts/PublicLayout.jsx` (thêm liên kết `Bảng xếp hạng` trên desktop và mobile menu)
- **Tạo mới:**
  - `frontend/src/components/stats/LeaderboardPanel.jsx`
  - `frontend/src/components/stats/StudentCharts.jsx`
  - `frontend/src/pages/LeaderboardPage.jsx`
- **Build Output:** cập nhật bundle production trong `backend/src/main/resources/static/` (giữ nguyên toàn bộ `151` tệp media).

---

## 7. Kết quả từng nhóm test `STATS` và `LEADERBOARD` (`WpE2StudentStatsLeaderboardTest`)

Tất cả 8 test method (phủ đủ 11 nhóm kịch bản yêu cầu) đều **PASS (`8/8`, `0` failures, `0` errors, `0` skipped)**:

| Nhóm kiểm thử | Phương thức kiểm thử | Kết quả & Xác minh chính |
|---|---|---|
| `STATS-01` | `stats01SessionAuthentication` | Guest nhận `401`; tài khoản bị khóa `is_active = FALSE` bị thu hồi phiên cũ (`401`); Student hợp lệ nhận `200`. |
| `STATS-02` | `stats02UserIsolation` | Student A truyền `?userId=studentB` nhận `403 Forbidden`; truyền param lạ chỉ trả đúng dữ liệu Student A. |
| `STATS-03` | `stats03SubmittedFilterAndNoDuplicateCount` | Chỉ đếm `SUBMITTED`; bỏ qua `IN_PROGRESS`, `exam_drafts` và replay cùng `submissionId` (`duplicateIgnored = true`). |
| `STATS-04` | `stats04McqCalculationExcludesNullAndSw` | 4 câu MCQ (3 đúng, 1 sai) -> `75.0%`; loại trừ dòng `is_correct IS NULL` và Speaking/Writing; `averageMcqScore10` không bị bài Speaking thuần `0.0` kéo tụt. |
| `STATS-05` & `STATS-06` | `stats05And06SkillAndPartAnalysis` | Listening (`3/5 = 60.0%`, `295`) và Reading (`3/6 = 50.0%`, `250`) tách biệt; xác định `weakestPart = Part 2 (0.0%)`; học viên chỉ có 1 câu Part 5 -> `weakestPart = null`. |
| `STATS-07` | `stats07PeriodFilter` | `7d` (1 lượt), `30d` (2 lượt), `all` (3 lượt); `period=invalid_range` trả `400 Bad Request`. |
| `LEADERBOARD-01`, `02`, `03` | `leaderboard010203EligibilityRankingPrivacy` | Loại trừ `ADMIN`, `is_active = FALSE`, `IN_PROGRESS`, `PRACTICE`, `SPEAKING`; chỉ giữ 1 thành tích cao nhất mỗi học viên; đồng điểm đúng thứ tự `accuracyRatio` -> `submitted_at ASC`; không lộ PII (`email`, `phone`, `password`, `userId`, `role`) và không xuất hiện `@gmail.com`; `?limit=0` & `?limit=51` trả `400`. |
| `LEADERBOARD-04` | `leaderboard04EmptyState` | Khi không có dữ liệu đủ điều kiện xếp hạng, trả `200 OK` với `totalRankedStudents = 0`, `entries = []` (không lỗi `500`). |

---

## 8. Kết quả Frontend Build

Lệnh thực thi tại `frontend/`: `npm run build`
- Kết quả: **PASS (`exit code 0`)**, `1,626 modules transformed`, build hoàn tất trong `3.17s` tại `backend/src/main/resources/static/`.
- Kiểm tra media tĩnh: `STATIC_MEDIA_FILES=151` tệp dưới `backend/src/main/resources/static/media` được bảo toàn đầy đủ.

---

## 9. Backend Clean Test & Hồi quy (`mvnw.cmd clean test`)

Lệnh xác minh cuối cùng tại `backend/`:
```powershell
.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"
```
- **Tổng hợp toàn cục:** **`Tests run: 127, Failures: 0, Errors: 0, Skipped: 0`** (`BUILD SUCCESS`, `49.852 s`, 28 suite test).
- Kết quả các suite hồi quy trọng điểm:
  - `WpBSecureSubmissionTest`: `5/5 PASS`
  - `WpCSessionAndIdorTest`: `5/5 PASS`
  - `WpDTypedDtoAndLearnerProtectionTest`: `4/4 PASS`
  - `WpESecureQuestionScopeTest`: `3/3 PASS`
  - `WpE2StudentStatsLeaderboardTest`: `8/8 PASS`
  - `MockTest01Full4SkillsTest`: `5/5 PASS`
  - `MockTestExpansionSplitTest`: `2/2 PASS`
  - `SwaggerDocTest`: `1/1 PASS` (xác nhận `docs/api/openapi.json` khớp Schema & Paths của Controller mới)
  - `SpaRoutingTest`: `2/2 PASS`

---

## 10. Bằng chứng Database cho các phép tính quan trọng

1. **Tính chính xác MCQ & loại `is_correct IS NULL` / S&W (`STATS-04`):**
   - Bản ghi `exam_results`: lượt thi trộn chứa 4 câu MCQ (3 đúng, 1 sai), 1 câu `is_correct = NULL` (`PENDING_REVIEW`) và 1 câu `WRITING` (`is_correct = NULL`, `total_questions = 6`).
   - Truy vấn `StudentStatsService.fetchSubmittedDetailBuckets()` lọc `ued.is_correct IS NOT NULL AND UPPER(COALESCE(ued.question_type, q.question_type, 'MCQ')) NOT IN ('SPEAKING', 'WRITING')` thu được đúng `mcq_total = 4`, `mcq_correct = 3` (`75.0%`), bảo vệ mẫu số không bị tăng thành `5` hay `6`.
2. **Tách biệt S&W & bảo toàn điểm TB trắc nghiệm:**
   - Khi cùng tài khoản có thêm lượt `PRACTICE` thuần `SPEAKING` (`score = 0.0`, 2 nhiệm vụ Speaking với 1 `PENDING_REVIEW` có audio URL và 1 `UNANSWERED`), DB ghi nhận `speakingAttemptsCount = 1`, `speakingTasksTotal = 2`, `speakingTasksCompleted = 1`, trong khi `averageMcqScore10` giữ nguyên `7.5` từ lượt có MCQ.
3. **Tính công bằng & phá hòa bảng xếp hạng (`LEADERBOARD-01..03`):**
   - Học viên có 2 lượt `MOCK FULL_TEST` L&R (`920` điểm và `960` điểm): truy vấn `ROW_NUMBER() OVER (PARTITION BY u.id ORDER BY ...)` chỉ chọn 1 dòng `960` điểm.
   - Ba học viên cùng đạt `900` điểm TOEIC L&R (`450 + 450`): người đạt tỷ lệ đúng `90%` (`90/100`) đứng trên hai người đạt `80%` (`80/100`); giữa hai người cùng `80%`, người có `submitted_at` sớm hơn 4 ngày đứng trước.

---

## 11. Các giới hạn còn lại

1. **Chưa có trường ảnh đại diện (`avatar_url`) trong bảng `users`:** Bảng xếp hạng sử dụng chữ/tên hiển thị chuẩn và huy hiệu thứ hạng `#1`–`#3`, chưa gán avatar cá nhân vì schema hiện tại chưa lưu trường này (không thêm cột DB ngoài phạm vi WP-E2).
2. **Điểm TOEIC chuẩn 990 trên bảng xếp hạng chỉ áp dụng cho bài `MOCK FULL_TEST` đủ cả Listening & Reading:** Các bài luyện tập từng Part, bài chỉ có Reading/Listening đơn lẻ, và bài Speaking/Writing tự đánh giá được loại có chủ đích để tránh so sánh khập khiễng. Nếu hệ thống mở rộng thêm bài thi thử 1 kỹ năng xếp hạng riêng trong tương lai, cần thiết kế tab xếp hạng tách biệt.
3. **Speaking & Writing chưa có điểm chấm tự động:** Thống kê S/W chỉ phản ánh mức độ hoàn thành (`PENDING_REVIEW` / `SELF_EVALUATION`) thay vì gán điểm số.
4. **Kiểm thử thủ công trên trình duyệt thực tế & PostgreSQL 18 QA:** Các test tự động WP-E2 đã chạy trên H2 PostgreSQL Mode (`127/127 PASS`) cùng với React production build (`vite build`). Trải nghiệm giao diện trực tiếp trên Chrome/Edge với dữ liệu PostgreSQL QA dành cho vòng QA/Tester (hoặc WP-F/WP-G sau khi nghiệm thu WP-E2).

---

**Điểm dừng:** Đã hoàn thành toàn bộ WP-E2 theo phạm vi phê duyệt. Dừng tại đây chờ nghiệm thu trước khi chuyển sang WP-F hoặc WP-G.
