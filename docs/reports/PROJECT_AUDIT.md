# PROJECT AUDIT – GOTOEIC (NHÓM 5)

> **Phạm vi kiểm tra:** Toàn bộ source code, cấu trúc CSDL (`gotoeic.sql` — nay đặt tại `database/schema/gotoeic.sql` — và H2 test schema), tài liệu `docs/`, `README.md`, đối chiếu với Kế hoạch thực hiện, Báo cáo tuần 1–6 và Báo cáo hoàn thiện dự án (`BaoCao_HoanThien_Nhom05.docx`).  
> **Thời điểm cập nhật gần nhất:** Ngày 09/12/2026 (sau khi đóng **WP-1**, **WP-2**, **WP-3** và hoàn tất **WP-4 – Account & Profile**; phạm vi dự án là **Website thuần túy**, không phát triển hay kiểm thử Mobile App).  
> **Lưu ý nguyên tắc:** Đánh giá thuần túy trên mã nguồn, cấu hình và kết quả chạy kiểm thử thực tế; không mặc định hoàn thành theo văn bản báo cáo.

---

> **Cập nhật định hướng & tiến độ (10/12/2026):** Chủ dự án đã xác nhận **GoToeic là dự án Website (không làm Mobile App), Frontend dùng ReactJS + Vite + Tailwind CSS + React Router + API Client**; giữ nguyên Backend **Java Spring Boot (`JdbcTemplate` + `HttpSession` + `BCrypt`) + PostgreSQL 18**. Hiện **WP-1**, **WP-2**, **WP-3 (`34/34 WP3_CHECK PASS` trên PostgreSQL 18)** đã `DONE`; **WP-4** giữ trạng thái **`IN PROGRESS`** chờ test SMTP thật trên Windows 11; và **GoToeic – Mock Test 01 (Full 4 Skills)** đã hoàn thiện đồng bộ (`16` bảng DB, `219` câu hỏi, `42` stimuli, `13` ảnh JPG, `60` MP3, phòng thi 4 kỹ năng tách biệt + Practice + `MediaRecorder` + Review đa tầng + `/api/history/{id}/details`, đạt `74/74` JUnit trên H2 & `vite build` exit 0). Xem [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) và [PROJECT_COMPLETION_ROADMAP.md](PROJECT_COMPLETION_ROADMAP.md).

## 1. Tóm tắt tình trạng thực tế của dự án

Dự án GoToeic hiện ở mức **MVP Backend (~35–40% tổng phạm vi BTL) + Frontend HTML/Bootstrap chưa đạt chuẩn công nghệ bắt buộc**. Cụ thể:

- **Những gì đang chạy được (Core Happy Path):**
  - Backend Spring Boot 4.1.2 biên dịch sạch, bộ kiểm thử tự động JUnit/MockMvc trên H2 in-memory chạy qua **36/36 test cases** (với điều kiện cấu hình ByteBuddy `-javaagent` trên JDK 21 khi dynamic attach bị chặn).
  - Đăng ký (`POST /api/auth/register`), Đăng nhập (`POST /api/auth/login`), Kiểm tra phiên (`GET /api/auth/me`), Đăng xuất (`POST /api/auth/logout`) dùng `HttpSession` + mã hóa BCrypt (kèm nâng cấp mật khẩu plaintext khi đăng nhập hợp lệ).
  - CRUD Câu hỏi (`GET/POST/PUT/DELETE /api/questions`), CRUD Đề thi kèm phân trang & tìm kiếm/lọc kỹ năng (`GET/POST/PUT/DELETE /api/exams`), nộp bài chấm điểm thang 10 & thang 990 lưu `exam_results` + `user_exam_details` (`POST /api/exam/submit`), xem lịch sử cơ bản (`GET/POST /api/history`), đếm tổng số Dashboard (`GET /api/admin/statistics`).
  - Phân quyền `AdminInterceptor` chặn `POST/PUT/DELETE` trên `/api/questions/**`, `/api/exams/**`, `/api/admin/**` (trả `403` nếu không phải session `ADMIN`); `POST /api/exam/submit` và `/api/history` bắt buộc session và chống giả mạo `userId`.
- **Những lỗ hổng nghiêm trọng & phần còn thiếu/giả lập:**
  - **Lệch đồng bộ 2 bản Frontend:** `frontend/` (`index.html` 2168 dòng, `admin.html` 1427 dòng) là bản có ghép API, còn `backend/src/main/resources/static/` (`index.html` 1838 dòng, `admin.html` 1105 dòng) là bản prototype cứng hoàn toàn dùng dữ liệu giả. Spring Boot phục vụ thư mục `static/`, nên mở `http://localhost:8080/index.html` hoặc `/admin.html` đang chạy bản cũ bị hỏng/giả lập.
  - **Lỗi khởi tạo & đăng ký ở `frontend/index.html`:** `loadExamsFromApi()` và `restoreSession()` được định nghĩa nhưng **không bao giờ được gọi khi tải trang**, khiến danh sách đề thi treo vĩnh viễn ở `"Đang tải danh sách đề thi từ hệ thống..."` và F5 mất trạng thái đăng nhập UI; `handleRegister()` gọi `resp.json()` **hai lần** khi API lỗi gây crash `TypeError`.
  - **Lỗi Sửa câu hỏi Speaking/Writing & Xem chi tiết đề ở `frontend/admin.html`:** `editQuestion()` ép `qPart` về `'Part 5'` nếu không nằm trong `Part 1..7`; `viewExam()` kỳ vọng `q.correctAnswer` từ `GET /api/exams/{id}` nhưng API đã ẩn trường này nên không tô đáp án đúng.
  - **Nhiều chức năng trong Báo cáo tuần 5–6 & 21 Use Cases chưa có backend hoặc chỉ là HTML tĩnh:** Quản lý User (`/api/users`), Danh mục (`topics`/`levels`/`parts`), Thống kê chi tiết (`/api/stats`, `/api/stats/users/{id}`), Bảng xếp hạng (Leaderboard), Luyện tập theo Part/Topic/Level, Xem lại chi tiết từng câu từ lịch sử (`user_exam_details`), Hồ sơ/Đổi/Quên mật khẩu, Nhập/Xuất Excel (`.xlsx`), Upload audio/image, Khóa đăng nhập sai 3 lần (HTTP 429), bộ dữ liệu `Data_TOEIC_Mau.sql` (chỉ có 2 câu Part 5 mẫu).

---

## 2. Cấu trúc thư mục & Hiện trạng đồng bộ Frontend – Static

| Đường dẫn | Vai trò thực tế | Trạng thái đồng bộ |
|---|---|---|
| [pom.xml](../../backend/pom.xml) | Cấu hình Maven, Spring Boot 4.1.2, JDK 21 | Hoạt động (thiếu Apache POI cho Excel) |
| [database/schema/gotoeic.sql](../../database/schema/gotoeic.sql) | Script PostgreSQL 8 bảng + seed tối thiểu | Chạy được, thiếu seed TOEIC 4 kỹ năng & các cột mở rộng theo UC |
| [README.md](../../README.md) | Hướng dẫn chạy PostgreSQL + Backend + Live Server | Sơ sài, không nhắc `static/` bị cũ và yêu cầu session/cổng |
| [backend/src/main/java/com/nhom5/toeicbackend/](../../backend/src/main/java/com/nhom5/toeicbackend/ToeicBackendApplication.java) | Toàn bộ code Backend (1 App, 3 Config, 7 Controller, 2 Service + 2 Impl, 5 DAO + 5 Impl, 6 Model) | Hoạt động một phần; thiếu các module mở rộng |
| [backend/src/test/java/com/nhom5/toeicbackend/](../../backend/src/test/java/com/nhom5/toeicbackend/AdminCrudTest.java) | 10 class test JUnit 5 / MockMvc dùng H2 | 36/36 test PASS khi có `-javaagent` ByteBuddy |
| `frontend/index.html` *(lịch sử pre-WP-1)* | Giao diện Sinh viên bản ghép API (2168 dòng) | **Khác SHA256** với `static/index.html`; thiếu gọi hàm init khi mở trang |
| `frontend/admin.html` *(lịch sử pre-WP-1)* | Giao diện Admin bản ghép API Câu hỏi/Đề thi/Stats (1427 dòng) | **Khác SHA256** với `static/admin.html`; nhiều tab còn HTML tĩnh |
| `backend/src/main/resources/static/index.html` *(lịch sử pre-WP-1)* | Bản prototype cũ (1838 dòng, `DB_USERS`, `SAMPLE_EXAM_QUESTIONS`) | **Bị Spring Boot phục vụ mặc định tại `http://localhost:8080/`** |
| `backend/src/main/resources/static/admin.html` *(lịch sử pre-WP-1)* | Bản mockup cũ (1105 dòng, số cứng, `alert()`, thao tác DOM giả) | **Bị Spring Boot phục vụ mặc định tại `http://localhost:8080/admin.html`** |
| [docs/api/openapi.json](../api/openapi.json) | File OpenAPI tĩnh (v1.0.0, 701 dòng) | Lỗi thời so với Controller thực tế |
| [docs/api/GoToeic.postman_collection.json](../api/GoToeic.postman_collection.json) | Bộ test Postman (990 dòng) | Có nhiều request lỗi thời/fail với code hiện tại |
| [docs/qa/KIEM_THU.md](../qa/KIEM_THU.md) | Tài liệu kiểm thử (108 dòng) | Lỗi thời (ghi 25 test, 5 bảng schema, bug cũ) |

---

## 3. Công nghệ & Thư viện thực tế vs Tài liệu

| Thành phần | Trong Báo cáo (T1–T6 & Hoàn thiện Chương 1–3) | Thực tế trong Source Code ([pom.xml](../../backend/pom.xml) & HTML) |
|---|---|---|
| Ngôn ngữ & Runtime | Java 21 / Chương 4 ghi Java 25 | Java 21 (`<java.version>21</java.version>`, JDK thực tế `21.0.11`) |
| Backend Framework | Spring Boot | Spring Boot `4.1.2` (`spring-boot-starter-webmvc`) |
| Truy cập CSDL | "Spring Data JPA" (Báo cáo tuần) vs "Spring Data JDBC" (Chương 4) | `spring-boot-starter-data-jdbc` nhưng dùng thuần **`JdbcTemplate` + `BeanPropertyRowMapper`/`RowMapper`** (không có `@Entity` / `JpaRepository` hay `CrudRepository`) |
| Bảo mật & Xác thực | "Spring Security + JWT" (Báo cáo tuần 1–6) | Chỉ dùng `spring-security-crypto` (`BCryptPasswordEncoder`) + **`HttpSession` + `AdminInterceptor`**; hoàn toàn **không có Spring Security Filter Chain hay JWT** |
| Frontend Stack | **Yêu cầu bắt buộc:** ReactJS + Vite + Tailwind CSS + React Router + API Client | **Vanilla HTML5 + JavaScript (Fetch API) + Bootstrap `5.3.3` + Bootstrap Icons `1.11.3`** (CDN); chưa có `package.json`, `vite.config`, hay mã nguồn React — **cần chuyển đổi ở WP-1** |
| Thư viện biểu đồ | Chart.js (Báo cáo Tuần 5) | **Không có** script Chart.js trong cả `index.html` lẫn `admin.html` |
| Xử lý Excel / Mail | Nhập/Xuất `.xlsx` (UC 3.2.20, 3.2.21); gửi email quên mật khẩu (UC 3.2.5) | **Không có** `apache-poi` hay `spring-boot-starter-mail` trong `pom.xml` |
| API Docs & Test DB | Swagger UI + PostgreSQL 15+ + H2 test | `springdoc-openapi-starter-webmvc-ui:3.2.0`, PostgreSQL JDBC (`runtime`), H2 (`test`) |

---

## 4. Kiểm tra Cơ sở dữ liệu (`gotoeic.sql` & H2 Test Schema)

### 4.1. Cấu trúc Schema sau nâng cấp WP-3 (`10` bảng trong [gotoeic.sql](../../database/schema/gotoeic.sql) và [schema.sql](../../backend/src/test/resources/schema.sql))

1. `users` (`id`, `email`, `password`, `full_name`, `role`, `is_active`, `created_at`, `reset_token`, `reset_token_expires_at`)
2. `exams` (`id`, `title`, `description`, `duration_minutes`, `is_public`, `created_by`, `created_at`)
3. `parts` (`id`, `code`, `name`, `skill`, `description`, `default_question_count`, `sort_order`) — đã seed 9 Part (`Part 1..7`, `Speaking`, `Writing`) + có `PartDAO`
4. `topics` (`id`, `name`, `description`) — đã seed 8 chủ đề ở `docs/Data_TOEIC_Mau.sql` + có `TopicDAO`
5. `levels` (`id`, `name`, `description`, `sort_order`) — đã seed 4 mức độ ở `docs/Data_TOEIC_Mau.sql` + có `LevelDAO`
6. `questions` (`id`, `content`, `option_a..d TEXT NULL`, `correct_answer NULL CHECK ('A'..'D')`, `explanation`, `part`, `part_id`, `question_type`, `passage_text`, `sample_answer`, `time_note`, `keywords`, `audio_url`, `image_url`, `topic_id`, `level_id`, `created_at`)
7. `exams_questions` (`exam_id`, `question_id`, `order_index`)
8. `exam_results` (`id`, `user_id`, `exam_id` `ON DELETE RESTRICT`, `score`, `total_correct`, `total_questions`, `submitted_at`, `exam_type`, `status`, `started_at`, `duration_seconds`, `part`, `topic_id`, `level_id`, `submission_id` + unique `uq_exam_results_submission`)
9. `user_exam_details` (`id`, `selected_option`, `is_correct` SMALLINT, `questions_id` `ON DELETE RESTRICT`, `user_exam_id`, `is_flagged`, `response_text`, `audio_response_url`)
10. `login_attempts` (`email PK`, `failed_attempts`, `locked_until`, `updated_at`)

### 4.2. Trạng thái dữ liệu & xác thực PostgreSQL
- Đã tạo [Data_TOEIC_Mau.sql](../../database/seed/Data_TOEIC_Mau.sql) (**54 câu bổ sung độc lập** đủ 4 kỹ năng Part 1–7, Speaking, Writing, kèm 5 ảnh minh họa SVG thật trong `frontend/public/media/toeic/` và cập nhật `COALESCE` an toàn cho 3 câu cũ gồm câu `Ms. Johnson...` để tổng hợp thành **57 câu / 3 đề / 57 liên kết** trên PostgreSQL live sau khi chạy [wp3_remediate_postgres.sql](../../scripts/wp3_remediate_postgres.sql)). Chưa có file audio `.mp3`/`.wav` thật cho các câu Listening (hiện dùng `passage_text` + `audio_url = NULL` cho tới WP-6 Upload).
- Đã xác thực trực tiếp trên PostgreSQL 18 (`toeic_web_db`) qua `.\scripts\run_wp3_postgres_migration.ps1 -PostVerifyOnly` (READ-ONLY) và đạt **34/34 `WP3_CHECK PASS`**: `57 questions` (`54` dataset mới [`44` L&R + `10` S&W] + `3` câu gốc), `3 exams`, `57 exams_questions`, `9 parts`, `8 topics`, `4 levels`, zero orphan FK/trùng lặp. Lỗi assertion `dataset_questions_count = 44` ban đầu (do điều kiện lọc theo tiền tố nội dung `LIKE '[Part %'` bỏ sót `10` câu Part 5 mới) đã được xử lý triệt để bằng truy vấn quan hệ READ-ONLY trong [wp3_post_verify_postgres.sql](../../scripts/wp3_post_verify_postgres.sql) mà không sửa dữ liệu PostgreSQL.

---

## 5. Kiểm tra Backend (Controller – Service – DAO – Model)

### 5.1. Danh sách API thực tế đang tồn tại

| Controller | Endpoint thực tế | Chức năng & Ghi chú kỹ thuật |
|---|---|---|
| [AuthController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java) | `GET /api/auth/csrf`, `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout`, `POST /api/auth/register` | Cấp CSRF token `SecureRandom` theo `HttpSession` (`GET /api/auth/csrf` hỗ trợ cả khách), login khóa 3 lần sai (`429`), xoay `sessionId` + `csrfToken`, bảo vệ mọi `POST/PUT/PATCH/DELETE` qua `CsrfInterceptor` Servlet Filter (WP-2, WP-4, WP-4A). |
| | `GET/PUT /api/auth/profile`, `POST /api/auth/change-password`, `POST /api/auth/forgot-password`, `GET /api/auth/reset-password/validate`, `POST /api/auth/reset-password` | Hồ sơ cá nhân (`fullName`, khóa `email`/`role`), đổi MK (`currentPassword` BCrypt + xoay `sessionId`/`csrfToken`), quên/đặt lại MK token SHA-256 15 phút dùng 1 lần, rate-limit `429`, gửi mail HTML+text qua `JavaMailSender` (`WP-4B`), fail-fast production & chống dò email (WP-4). |
| [DangNhapController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/DangNhapController.java) | `POST /api/dangnhap/kiemTraDangNhap`, `/api/dang-nhap/kiemTraDangNhap`, `/dangKy` | Controller tương thích Sequence Diagram. **Lỗi nghiêm trọng:** `kiemTraDangNhap` **không nhận `HttpSession`**, nên đăng nhập qua endpoint này không tạo phiên làm việc. |
| [QuestionController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/QuestionController.java) | `GET /api/questions`, `GET /api/questions/{id}` | Công khai qua `AdminInterceptor`. **Lộ đáp án (`correctAnswer`)** cho mọi người dùng; không có lọc/phân trang server. |
| | `POST /api/questions`, `PUT /api/questions/{id}`, `DELETE /api/questions/{id}` | Cần session `ADMIN`. Trả `String` thuần + HTTP 200 cho `POST` (chưa trả JSON chuẩn như `ExamController` hay HTTP 201 như Báo cáo Tuần 4/Hoàn thiện ghi). `PUT` xóa sạch liên kết `exams_questions` của câu hỏi và gán lại duy nhất 1 `examId`. Không chặn xóa khi câu hỏi đã có trong `user_exam_details` (gây cascade mất lịch sử làm bài). |
| [ExamController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ExamController.java) | `GET /api/exams` | Công khai; hỗ trợ `page`, `size`, `search`, `skill` (`lr`/`sw`/`both`), trả header `X-Total-Count`. |
| | `GET /api/exams/{id}` | Công khai; **đã ẩn `correctAnswer`** trong từng item, nhưng `questionCount` & mảng câu hỏi vẫn lấy toàn bộ không có cờ `is_public`. Hệ quả phụ: `admin.html` gọi endpoint này để xem chi tiết nên không hiển thị được đáp án đúng! |
| | `POST /api/exams`, `PUT /api/exams/{id}`, `DELETE /api/exams/{id}` | Cần session `ADMIN`. Chỉ lưu `title`, `description`, `durationMinutes` (không cho chọn/sắp xếp danh sách câu hỏi vào đề; không chặn sửa/xóa đề đã có lượt thi). |
| [NopBaiController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/NopBaiController.java) | `GET /api/exam/info/{examId}` | Công khai. Trả raw `List<Question>` từ `NopBaiServiceImpl` -> **Vẫn lộ `correctAnswer` trước khi nộp bài** (Bug #14 chưa sửa hết). |
| | `POST /api/exam/submit` | Yêu cầu `@SessionAttribute("userId")`; chặn nộp thay người khác (`403`). **Chặn nộp bài trắng (`400`)** -> mâu thuẫn với nộp tự động khi hết giờ & ca test `IT_03` trong báo cáo. |
| [ExamResultController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ExamResultController.java) | `GET /api/history?userId=...`, `GET /api/history/{id}`, `POST /api/history` | Yêu cầu session trùng `userId` (`401`/`403`). **Thiếu truy vấn bảng `user_exam_details`**, nên `GET /api/history/{id}` chỉ trả điểm tổng quát, học viên không thể xem lại từng câu đã chọn/đúng-sai từ lịch sử. |
| [ThongKeController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ThongKeController.java) | `GET /api/admin/statistics` | Cần session `ADMIN`. Chỉ trả 3 con số đếm (`totalUsers`, `totalQuestions`, `totalExams`). |

### 5.2. Thành phần Backend đã khai báo nhưng chưa hoạt động / còn thiếu hoàn toàn

- **Alias Sequence Diagram đã mất:** `NopBaiController` không có `@RequestMapping("/api/nopbai")` hay `/api/nop-bai` dù Postman & `openapi.json` vẫn liệt kê.
- **`UserDAO` & `AdminInterceptor` treo:** [UserDAO.java](../../backend/src/main/java/com/nhom5/toeicbackend/dao/UserDAO.java) có `findAll()`, `save()`, `update()`, `delete()` và [WebConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java) đã gắn `/api/users/**` vào `AdminInterceptor`, nhưng **chưa tạo `UserController`**.
- **Model chết:** [ExamResultDetail.java](../../backend/src/main/java/com/nhom5/toeicbackend/model/ExamResultDetail.java) và `SubmitRequest.java` *(đã xóa ở đợt dọn dẹp sau WP-8)* không được Controller/DAO nào dùng.
- **Thiếu hoàn toàn:** Controller/Service/DAO cho `Topics`, `Levels`, `Parts`; Thống kê chi tiết (`/api/stats`, `/api/stats/users/{id}`, phân bố điểm, tỷ lệ đúng theo Part, lượt nộp gần đây); Bảng xếp hạng Top 10; Luyện tập theo Part/Topic/Level; Hồ sơ/Đổi mật khẩu/Quên & Đặt lại mật khẩu; Upload `.mp3`/`.jpg`/`.png`; Nhập/Xuất Excel `.xlsx` & CSV.
- **An toàn cấu hình:** [application.properties](../../backend/src/main/resources/application.properties.example) *(được cấu hình cục bộ qua `application.properties` nằm trong `backend/.gitignore`)* hiện trước WP-2 từng chứa mật khẩu PostgreSQL cục bộ dạng plaintext (nay đã tách khỏi repo).

---

## 6. Kiểm tra Frontend & Tích hợp Hệ thống

### 6.1. `frontend/index.html` (Trang Sinh viên & Khách)
- **Tích hợp thực:** Form Đăng nhập (`POST /api/auth/login`), Đăng xuất (`POST /api/auth/logout`), Bảng đề thi gọi `GET /api/exams` (có phân trang + search + lọc kỹ năng `lr`/`sw`), Tải đề thi (`GET /api/exams/{id}`), Nộp bài (`POST /api/exam/submit` kèm `credentials: 'include'`), Modal Lịch sử (`GET /api/history?userId=...`).
- **Lỗi nghiêm trọng cản trở sử dụng:**
  1. **Không tự tải dữ liệu lúc mở trang:** Phần `KHỞI TẠO` (dòng 2160–2166) chỉ gọi `renderPractice()` và `renderQuiz()`, **không gọi `loadExamsFromApi()` và `restoreSession()`**. Người dùng vừa mở trang thấy `"Đang tải danh sách đề thi từ hệ thống..."` mãi mãi đến khi gõ tìm kiếm hoặc đổi bộ lọc; F5 mất session giao diện dù cookie còn sống.
  2. **Crash khi đăng ký lỗi (`handleRegister` dòng 2118–2135):** Đọc `const registration = await resp.json()`, rồi trong nhánh `else` lại gọi `const errorData = await resp.json()` lần thứ 2 -> trình duyệt ném `TypeError: body stream already read` và hiện sai thông báo `"Không thể kết nối đến máy chủ Backend!"`.
  3. **Sai lệch công thức điểm TOEIC ở Lịch sử:** `confirmSubmitExam()` lấy `result.scoreToeic` (`Math.round(ratio * 990)`), nhưng `openHistoryModal()` (dòng 1782) vẫn tự tính `Math.min(990, Math.round(h.totalCorrect * 85 + 100))` (lệch khi số câu khác 10, nộp 0 câu vẫn ra 100 điểm).
- **Tính năng giả lập / chưa ghép Backend:**
  - **Quiz thử ở Hero:** Dùng mảng `QUIZ` tĩnh 2 câu.
  - **Tab Luyện tập (Nghe/Nói/Đọc/Viết):** Nhấn "Luyện tập" chỉ kéo xuống bảng đề thi và lọc `lr`/`sw`, chưa có luồng luyện tập không tính giờ theo Part/Topic/Level.
  - **Phòng thi 4 kỹ năng:** `reading_split` và `listening_split` có code render trong `renderExamQuestions()` (dòng 1098–1160) nhưng `normalizeQuestions()` (dòng 921–952) **chỉ sinh ra `''`, `'speaking'` hoặc `'writing_essay'`**, nên giao diện split-screen, `<audio>`, `imageUrl` **không bao giờ kích hoạt**; `simulatePlayAudio` chỉ bật Toast giả; nút Ghi âm Speaking chỉ chạy đồng hồ đếm ngược + CSS sóng âm + `alert()` và gán ngầm `userAnswers[qid] = 0` (tương đương đáp án `'A'` khi nộp!); bài Writing cũng gửi `'A'` thay vì lưu bài viết lên server.
  - **Hồ sơ (`profileModal`), Tiến độ (`progressModal`), Quên mật khẩu (`forgotForm`):** 100% thao tác RAM / HTML tĩnh, không gọi API nào.

### 6.2. `frontend/admin.html` (Trang Quản trị)
- **Tích hợp thực:** Check phiên `/api/auth/me`, đăng nhập/xuất Admin, Dashboard 3 KPI + biểu đồ tiến trình số câu theo Part 1–7 và số câu theo đề, CRUD Câu hỏi (`/api/questions`), CRUD + xem chi tiết Đề thi (`/api/exams`).
- **Lỗi & Giới hạn nghiệp vụ:**
  1. **Lỗi sửa câu hỏi Speaking/Writing (dòng 987):** `editQuestion(id)` kiểm tra `PARTS.includes(q.part) ? q.part : 'Part 5'` mà mảng `PARTS` (dòng 587) chỉ chứa `Part 1..Part 7` -> mọi câu `Speaking`/`Writing` khi bấm Sửa bị đổi `qPart` thành `'Part 5'`; ô lọc `#questPartFilter` cũng thiếu Speaking/Writing.
  2. **Xem chi tiết đề thi mất đáp án đúng (dòng 1198):** `viewExam(id)` dùng `GET /api/exams/{id}` vốn đã ẩn `correctAnswer` -> Admin không thấy đáp án nào được đánh dấu đúng.
  3. **Thiếu trường & phân trang Ngân hàng câu hỏi:** Modal Thêm/Sửa câu hỏi không có ô nhập `audioUrl`, `imageUrl`, `topicId`, `levelId`; bảng câu hỏi tải toàn bộ không phân trang.
  4. **4 tab còn lại là giao diện tĩnh / stub:** Dashboard thiếu số liệu thật của `Phổ điểm` (toàn `0 SV (0%)`) và `Lịch sử nộp bài gần đây` (`"Chưa có bài nộp nào."`); tab `Speaking & Writing` (`SW_TASKS`), `Part & Chủ đề` (`viewPart`), `Tài khoản & Quyền` (`viewUser`), `Nhập / Xuất dữ liệu` (`viewImp`) hoàn toàn là dữ liệu tĩnh/placeholder (`#topicModal` & `#userModal` ghi `"Tính năng ... đang phát triển..."`, nút Import/Export không gắn `onclick`).

### 6.3. `backend/src/main/resources/static/` (Bản cũ đang chạy mặc định ở port 8080)
- Spring Boot mặc định phục vụ `static/index.html` và `static/admin.html`. Cả hai file này là phiên bản cũ trước khi ghép API (`DB_USERS`, `SAMPLE_EXAM_QUESTIONS`, không có `credentials: 'include'`, Admin thao tác bằng `alert()` và DOM ảo). Đây là nguyên nhân lớn khiến chạy app trực tiếp qua `http://localhost:8080` hoạt động sai hoàn toàn so với mở từ `frontend/`.

---

## 7. Phân quyền Khách – Sinh viên – Quản trị viên (RBAC)

| Nhóm quyền | Trạng thái hiện tại trong Backend | Khoảng trống cần xử lý |
|---|---|---|
| **Guest (Khách)** | Xem được `/api/exams`, `/api/exams/{id}`, `/api/exam/info/{id}`, `/api/questions/**`; bị chặn `401` ở `/api/exam/submit`, `/api/history/**`, `/api/auth/me` và `403` ở API ghi & `/api/admin/**`. | Vẫn đọc được `correctAnswer` qua `/api/questions` & `/api/exam/info/{id}`; chưa lọc chỉ hiển thị đề công khai (`is_public`). |
| **Student (Sinh viên)** | Nộp bài và chỉ xem/lưu lịch sử của chính mình nhờ kiểm tra `@SessionAttribute("userId")`. Bị chặn `403` ở `POST/PUT/DELETE` câu hỏi/đề thi & `/api/admin/**`. | Không gọi được API sửa hồ sơ/đổi mật khẩu/thống kê cá nhân/luyện tập vì chưa xây dựng API; đăng nhập qua `/api/dangnhap/*` không tạo được session. |
| **Admin (Quản trị)** | Được phép `POST/PUT/DELETE` câu hỏi, đề thi và xem `/api/admin/statistics` sau khi đăng nhập tạo session `role=ADMIN`. | Chưa có API quản lý User (`/api/users/**`), quản lý Danh mục, Upload file, Nhập/Xuất Excel; `GET /api/questions` chưa tách riêng góc nhìn Admin vs Student. |

---

## 8. Kết quả Build & Kiểm thử thực tế đã chạy trong phiên Audit

| Hạng mục kiểm thử | Lệnh đã chạy thực tế | Kết quả quan sát được |
|---|---|---|
| Biên dịch & JUnit Suite | `Set-Location backend; .\mvnw.cmd test -o "-Daether.syncContext.named.factory=noop" "-DargLine=-javaagent:<user-home>\.m2\repository\net\bytebuddy\byte-buddy-agent\1.18.15\byte-buddy-agent-1.18.15.jar"` *(từ WP-8 đã cấu hình sẵn trong `backend/pom.xml`)* | **`Tests run: 36, Failures: 0, Errors: 0, Skipped: 0`** — **BUILD SUCCESS** (23.148 s) trên H2 in-memory chế độ PostgreSQL.<br>Chi tiết: `AdminCrudTest` (3), `BackendTest` (10), `DangNhapTest` (3), `ExamResultControllerTest` (5), `LoginTest` (2), `LuongNghiepVuTest` (3), `NopBaiApiTest` (3), `NopBaiTest` (2), `SwaggerDocTest` (1), `ToeicBackendApplicationTests` (4). |
| Lưu ý chạy Maven trong môi trường hạn chế | `.\mvnw.cmd test` (mặc định không `-javaagent`) | Treo/corrupt kênh Surefire (`[attach] could not open (5) pipe \\.\pipe\javatool-...`) vì Mockito self-attach ByteBuddy động trên Java 21 bị từ chối quyền trong sandbox. Cần cấu hình sẵn `argLine` trong `pom.xml`. |
| Kiểm tra cú pháp JS | `node --check` cho inline `<script>` trích từ 4 file HTML | Exit code `0` cho cả 4 file (`frontend/index.html`, `frontend/admin.html`, `static/index.html`, `static/admin.html`). (Không kiểm tra được lỗi logic runtime như `loadExamsFromApi()` không được gọi hay `resp.json()` đọc 2 lần). |
| Kiểm thử PostgreSQL thật & Postman/E2E | Không chạy live server ngoài sandbox / không đụng Postgres trong giai đoạn audit-only | Khi đối chiếu mã nguồn với `docs/GoToeic.postman_collection.json`: phát hiện các request `/api/nopbai/*`, `Nop bai trang` (kỳ vọng 200), và thứ tự cookie session Admin/Student sẽ fail nếu chạy Collection Runner hiện tại. |

---

## 9. Bảng tổng hợp mâu thuẫn giữa Tài liệu – Báo cáo – Source Code

| # | Nguồn A | Nguồn B (hoặc Source thực tế) | Nội dung mâu thuẫn |
|---|---|---|---|
| 1 | Báo cáo Tuần 1–6 & Tên đề tài (đã được chủ dự án xác nhận bắt buộc ở Frontend) | Source code thực tế | Yêu cầu **ReactJS + Vite + Tailwind CSS** ở FE là bắt buộc, nhưng code hiện tại là Bootstrap 5 HTML/JS (cần di chuyển sang React ở WP-1). Về phía Backend, chủ dự án xác nhận giữ nguyên **`JdbcTemplate` + `HttpSession`** thay vì viết lại sang JPA/JWT. |
| 2 | Báo cáo Hoàn thiện (Hình 3.31 ERD) | `gotoeic.sql` & `schema.sql` | ERD mô tả 5 bảng (`USER_EXAM`, `questions.exam_id`), còn SQL triển khai **8 bảng** (`exams_questions`, `topics`, `levels`, `user_exam_details`). |
| 3 | Báo cáo Hoàn thiện (21 Use Cases mục 3.2) | `gotoeic.sql` & Code | Các UC yêu cầu bảng `PARTS`, `exams.is_public`, `users.reset_token`, `exam_results.exam_type`/`status`/`started_at`, `user_exam_details.is_flagged`, Part 2 chỉ 3 đáp án A–C -> hầu hết chưa có trong DB và code. |
| 4 | Báo cáo Tuần 5 | Source code thực tế | Báo cáo đã làm API Thống kê chi tiết (`Điểm TB, tỷ lệ theo Part`), Leaderboard Top 10, trang Thống kê Chart.js cho Student & Admin, API+UI Quản lý User, `Data_TOEIC_Mau.sql` (50–100 câu), `<audio controls>`, ô nhập Audio/Ảnh ở Admin -> **Không có cái nào tồn tại trong code**. |
| 5 | Báo cáo Hoàn thiện (Mục 4.3 – `IT_01`, Bug #5) | `DangNhapServiceImpl.java` / `AuthController.java` | Báo cáo ghi *"Đã sửa"* lỗi không giới hạn đăng nhập sai bằng cơ chế khóa 5 phút sau 3 lần sai (HTTP `429`), có ca test `IT_01.1..01.7` Pass -> **Không có trong mã nguồn**. |
| 6 | Báo cáo Hoàn thiện (Mục 4.3 – `TC_TK_*`, `IT_05`, `TC_SW_01`) | Controller & `OpenApiConfig.java` / `docs/openapi.json` | Báo cáo ghi test `GET /api/stats`, `GET /api/stats/users/{id}`, OpenAPI version `1.1.0` đều Pass -> **Các API này chưa từng tồn tại**, `OpenApiConfig` vẫn là `1.0.0`. |
| 7 | Báo cáo Hoàn thiện (Bug #6 & Postman mục 4) | `NopBaiController.java` | Báo cáo ghi đã sửa alias `/api/nopbai/*`, nhưng `NopBaiController` hiện chỉ map `/api/exam`. |
| 8 | Báo cáo Hoàn thiện (Bug #8 & `IT_03` / `TC_NB_03`) | `NopBaiController.java` (dòng 106–108) & `NopBaiApiTest.java` (dòng 98–111) | Báo cáo & tiêu đề `NopBaiApiTest` ghi nộp bài trắng trả `200` (0 điểm), nhưng code & assertion thực tế trong `NopBaiApiTest` kiểm tra **HTTP `400`** (`"Không thể nộp bài trắng"`). |
| 9 | Báo cáo Hoàn thiện (Bug #13, #14, #17) | Source code hiện tại | Báo cáo ghi Bug #13 (`/api/exam/submit` tin client `userId`) là *"Chưa sửa"* nhưng thực tế **đã sửa** ở `NopBaiController`; Bug #17 (Dashboard số cứng) ghi *"Chưa làm"* nhưng `frontend/admin.html` **đã ghép** `/api/admin/statistics` (dù `static/admin.html` vẫn số cứng); Bug #14 mới sửa ở `/api/exams/{id}`, chưa sửa ở `/api/exam/info/{id}` và `/api/questions`. |
| 10 | UC 3.2.4, 3.2.5, 3.2.14 | `DangNhapServiceImpl.java`, `index.html` | UC quy định mật khẩu tối thiểu **8 ký tự**, code & HTML đang validate tối thiểu **6 ký tự**. |
| 11 | `docs/KIEM_THU.md` | Bộ test thực tế trong `src/test/java` | Tài liệu ghi `Tests run: 25` và 5 bảng; thực tế có **36 test** trên **8 bảng**. |
