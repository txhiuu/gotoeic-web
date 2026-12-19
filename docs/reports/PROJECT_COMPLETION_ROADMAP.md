# PROJECT COMPLETION ROADMAP – GOTOEIC (REVISED: 4 PHASES / 8 WORK PACKAGES)

> **Định hướng kiến trúc bắt buộc (đã xác nhận ngày 09/12/2026):**
> ```
> ReactJS + Vite + Tailwind CSS + React Router + API Client
>                         |
>                         | REST API + Session Cookie (credentials: 'include')
>                         v
>        Java Spring Boot (Web MVC + JdbcTemplate + HttpSession + BCrypt)
>                         |
>                         v
>                    PostgreSQL
> ```
> **Ràng buộc:** Không tự ý đổi `JdbcTemplate` sang JPA hay `HttpSession` sang JWT; không tạo chức năng giả lập ở Frontend khi Backend chưa có API thật.

---

## 1. Sơ đồ phụ thuộc & Thứ tự triển khai tối ưu

```mermaid
flowchart LR
    WP1["WP-1: ReactJS Frontend Migration"] --> WP2["WP-2: Backend, API & Security"]
    WP2 --> WP3["WP-3: Database & TOEIC Dataset"]
    WP3 --> WP4["WP-4: Account & Profile"]
    WP3 --> WP5["WP-5: Student Learning & Exam"]
    WP3 --> WP6["WP-6: Admin Management"]
    WP5 --> WP7["WP-7: Analytics & Data Import/Export"]
    WP6 --> WP7
    WP4 --> WP8["WP-8: Quality Assurance & Deployment"]
    WP5 --> WP8
    WP7 --> WP8
```

**Thứ tự triển khai bắt buộc:**
1. **`WP-1`** phải làm đầu tiên để chuyển đổi nguồn mã nguồn Frontend chính thức sang **ReactJS + Vite + Tailwind CSS + React Router**, kết nối Session Cookie với Backend hiện tại và thiết lập build vào Spring Boot. Trong quá trình chuyển đổi, giữ nguyên phiên bản cũ dự phòng cho tới khi React đạt tương đương chức năng đang chạy và qua kiểm thử build/tích hợp, sau đó loại bỏ việc duy trì hai bộ Frontend độc lập.
2. **`WP-2`** xử lý toàn bộ lỗi bảo mật & API hiện có của Backend (lộ đáp án, brute-force 429, session parity, env config) mà không phá vỡ API đang hoạt động.
3. **`WP-3`** mở rộng an toàn PostgreSQL + H2 test schema cho 4 kỹ năng, Part/Topic/Level, bảo vệ lịch sử thi và nạp tối thiểu 50+ câu hỏi TOEIC mẫu.
4. **`WP-4`**, **`WP-5`**, **`WP-6`** triển khai các module nghiệp vụ thật cho Student và Admin sau khi nền BE + DB đã vững.
5. **`WP-7`** hoàn thiện Dashboard phân tích Chart.js + Nhập/Xuất Excel/CSV.
6. **`WP-8`** rà soát test toàn hệ thống (JUnit, Integration, React, PostgreSQL, Postman, Swagger), tối ưu Responsive và đóng gói Deploy/Demo.

---

## 2. Chi tiết 8 Work Package theo 4 Phase

### PHASE 1 – FOUNDATION, REACTJS & DATABASE

#### WP-1: ReactJS Frontend Migration (BẮT BUỘC TRƯỚC TIÊN)
1. **Mục tiêu:** Xây dựng kiến trúc Frontend chính thức bằng **ReactJS + Vite + Tailwind CSS + React Router + API Client**, chuyển đổi toàn bộ các trang Guest, Student và Admin đang hoạt động sang React với Session Cookie thực tế, khắc phục lỗi runtime của bản HTML cũ, và tích hợp build vào Spring Boot.
2. **Danh sách nhiệm vụ:**
   - Lưu giữ bản Vanilla HTML cũ làm tham chiếu an toàn trong lúc chuyển đổi (`legacy/` hoặc trước khi thay thế `static/`), không phát triển thêm tính năng bằng Vanilla JS.
   - Khởi tạo project **Vite + ReactJS + Tailwind CSS** trong `frontend/` với `react-router-dom` và icon library (`lucide-react`), cấu hình proxy dev (`/api` -> `http://localhost:8080`) và `build.outDir` xuất trực tiếp sang `../backend/src/main/resources/static` (kèm hỗ trợ SPA fallback route trên Spring Boot `WebConfig.java` để refresh URL `/admin`, `/exams/:id`, `/login` không bị 404).
   - Xây dựng tầng **API Client** tập trung (`src/api/client.js` dùng `fetch` với `credentials: 'include'`, chuẩn hóa xử lý lỗi HTTP/JSON/text) và các module `authApi`, `examApi`, `questionApi`, `historyApi`, `statsApi`.
   - Xây dựng `AuthContext` tự động gọi `GET /api/auth/me` khi khởi động app (khôi phục phiên sau F5) và bảo vệ route (`ProtectedRoute` cho Student & Admin).
   - Chuyển đổi toàn bộ màn hình đang có từ bản HTML cũ sang React Component/Page với trạng thái **Loading, Error, Empty State** và **Responsive PC / Tablet / Mobile**:
     - **Guest & Landing (`/`):** Hero + Quiz mẫu làm thử 2 câu, Tổng quan 4 kỹ năng, Khối lộ trình Luyện tập theo kỹ năng (nối sang bộ lọc đề; các chế độ Luyện tập riêng chưa có BE API hiển thị rõ trạng thái *"Đang phát triển — cần API Backend ở WP-5"*, không tạo mock), Danh sách đề thi thử kết nối thật `GET /api/exams` (tự tải ngay khi vào trang, search debounce, lọc kỹ năng `all/lr/sw`, phân trang), Hướng dẫn 3 bước.
     - **Auth (`/login`, `/register`, modal/tab Quên mật khẩu):** Đăng nhập (`POST /api/auth/login`), Đăng ký (`POST /api/auth/register` sửa triệt để lỗi đọc `resp.json()` hai lần), Đăng xuất (`POST /api/auth/logout`); form Quên mật khẩu thông báo trung thực chưa có Backend API (`WP-4`), **không giả lập gửi email thành công**.
     - **Student Exam Room & Result (`/exams/:id`, `/result`):** Tải đề `GET /api/exams/{id}`, đồng hồ đếm ngược, palette câu hỏi, đánh dấu xem lại, Next/Prev & cuộn nhanh, nộp bài `POST /api/exam/submit`, màn hình kết quả (điểm 10, `scoreToeic` từ BE, số câu đúng, thời gian làm) & xem lại đáp án + lời giải sau nộp. (Các phần Speaking mic / Audio URL / Writing nếu câu hỏi chưa có media thật hoặc chưa có API lưu riêng sẽ hiển thị trung thực theo dữ liệu trả về từ BE, không giả lập lưu thành công).
     - **Student History, Profile, Progress (`/history`, `/profile`, `/progress`):** `/history` gọi thật `GET /api/history?userId=...` và sửa công thức `scoreToeic` thống nhất với BE; `/profile` chỉ hiển thị thông tin thật từ phiên hiện tại và ghi rõ tính năng cập nhật/đổi mật khẩu chờ `WP-4`; `/progress` ghi rõ chờ API thống kê cá nhân `WP-5` (không hardcode `5.0 / 10`).
     - **Admin Console (`/admin/*`):** Layout Sidebar responsive (drawer/collapse trên mobile) + Header phiên Admin + Login Admin khi 401/403; Dashboard kết nối `/api/admin/statistics`, `/api/questions`, `/api/exams` (cảnh báo rõ khối phổ điểm & lịch sử nộp chờ `WP-7`); Quản lý Câu hỏi CRUD `/api/questions` (sửa lỗi `editQuestion()` giữ nguyên `Speaking`/`Writing` và bổ sung lọc S/W); Quản lý Đề thi CRUD `/api/exams` + xem chi tiết; tab Speaking & Writing tham khảo; các tab `Part & Chủ đề`, `Tài khoản & Quyền`, `Nhập / Xuất dữ liệu` hiển thị màn hình rõ ràng trạng thái chờ API ở `WP-6`/`WP-7` thay vì mock sửa xóa DOM giả.
   - Sau khi `npm run build` và kiểm thử React Frontend đạt tương đương chức năng, build bundle ra `backend/src/main/resources/static/` (xóa bản HTML mockup cũ ở `static/` và dọn backup để không duy trì 2 Frontend độc lập).
3. **Các chức năng liên quan:** Toàn bộ giao diện Guest, Student, Admin hiện có (`UC-01`, `UC-02`, `UC-03`, `UC-04`, `UC-08`, `UC-09`, `UC-10`, `UC-11`, `UC-15`, `UC-18`, `UC-19`, `UC-21` phần nền), `REQ-FE-01..10`.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `frontend/` (khởi tạo `package.json`, `vite.config.js`, `postcss.config.js`, `tailwind.config.js`, `index.html`, `src/**`)
   - `backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java` (thêm SPA route forwarding không đụng `/api/**` và giữ an toàn static resources)
   - `backend/src/main/resources/static/` (thay bằng output build của Vite sau khi kiểm thử xong)
5. **Kết quả đầu ra:** Ứng dụng ReactJS + Vite + Tailwind CSS chạy mượt ở dev server (`5173`) lẫn bundled trong Spring Boot (`8080`), giữ nguyên API Backend, không còn hai bản Frontend song song, không còn chức năng giả lập lừa người dùng.
6. **Tiêu chí nghiệm thu:**
   - `npm run build` thành công không lỗi, xuất bundle sạch vào `backend/src/main/resources/static/`.
   - Trang chủ tự tải danh sách đề thi và khôi phục session user sau F5.
   - Đăng nhập/đăng ký (kể cả báo lỗi trùng email)/đăng xuất, làm bài & nộp bài, xem lịch sử, Admin CRUD Câu hỏi (kể cả S/W) & Đề thi chạy thật với Backend Spring Boot.
   - Bộ test JUnit Backend hiện có (`36/36`) tiếp tục pass.
   - Giao diện hiển thị tốt trên Desktop (1280px+), Tablet (768px) và Mobile (375px).
7. **Các bài kiểm thử cần chạy:**
   - `npm run build` (tại `frontend/`).
   - `.\mvnw.cmd test` (tại `backend/` — xác nhận 36/36 tests không bị ảnh hưởng bởi SPA fallback hay static output).
   - Kiểm thử luồng E2E trên trình duyệt qua cả `localhost:5173` (dev proxy) và `localhost:8080` (Spring Boot static bundle).

---

#### WP-2: Backend, API & Security
1. **Mục tiêu:** Vá toàn bộ lỗ hổng bảo mật, lỗi logic Backend hiện tại và chuẩn hóa cấu hình môi trường/CORS/Session để phục vụ ổn định cho React Frontend.
2. **Danh sách nhiệm vụ:**
   - Khắc phục triệt để lỗ hổng lộ `correctAnswer` trước khi nộp bài ở `GET /api/exam/info/{examId}` (`NopBaiServiceImpl`) và `GET /api/questions/**` (`QuestionController` / `AdminInterceptor` — ẩn `correctAnswer` với non-ADMIN hoặc tách endpoint `/api/admin/questions` & `/api/admin/exams/{id}` cho Admin xem đáp án đúng ở `viewExam` & `editQuestion`).
   - Đồng bộ `HttpSession` cho `DangNhapController` (hoặc thống nhất logic login) và rà soát tương thích endpoint theo tài liệu (`/api/nopbai/*` nếu giữ alias Sequence Diagram).
   - Cài đặt cơ chế **chống brute-force đăng nhập**: sai mật khẩu 3 lần liên tiếp tạm khóa 5 phút (HTTP `429`, JSON `locked`, `lockedSeconds`, `soLanSaiConLai`), reset khi đăng nhập đúng.
   - Xử lý chính sách nộp bài khi hết giờ / nộp bài trắng (`NopBaiController`) thống nhất với Use Case Làm đề thi thử (nộp tự động hết giờ vẫn chấm 0 điểm và lưu thay vì trả 400 nếu có tham số auto-submit hoặc theo chuẩn bài thi).
   - Chuẩn hóa response JSON `{success, message}` và HTTP status (`201 Created` cho POST tạo mới) ở `QuestionController`.
   - Loại bỏ mật khẩu PostgreSQL plaintext khỏi `application.properties` bằng biến môi trường `${DB_PASSWORD:...}`, cấu hình CORS rõ ràng thay vì `"*"` mở rộng quá mức khi cần.
   - Bổ sung kiểm tra `role` & đồng bộ API error format cho React API Client.
3. **Các chức năng liên quan:** `UC-01`, `UC-08`, `UC-09`, `UC-18`, `UC-19`, Bug `#5`, `#6`, `#8`, `#9`, `#13`, `#14`.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `backend/src/main/java/com/nhom5/toeicbackend/config/AdminInterceptor.java`, `WebConfig.java`
   - `backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java`, `DangNhapController.java`, `QuestionController.java`, `ExamController.java`, `NopBaiController.java`
   - `backend/src/main/java/com/nhom5/toeicbackend/service/DangNhapServiceImpl.java`, `NopBaiServiceImpl.java`, thêm `LoginAttemptService.java`
   - `backend/src/main/resources/application.properties`, `application.properties.example`
   - `frontend/src/**` (cập nhật React API calls nếu endpoint Admin đọc chi tiết đề/câu hỏi tách riêng)
5. **Kết quả đầu ra:** Backend an toàn hơn: không lộ đáp án, chống dò mật khẩu 429, phản hồi JSON thống nhất, cấu hình DB an toàn qua biến môi trường.
6. **Tiêu chí nghiệm thu:**
   - Guest/Student gọi `/api/exams/{id}`, `/api/exam/info/{id}`, `/api/questions*` không nhận được `correctAnswer`.
   - Đăng nhập sai 3 lần trả HTTP `429`; đúng trước lần 3 thì reset.
   - Admin xem chi tiết đề thi vẫn thấy đáp án đúng qua session `ADMIN`.
7. **Các bài kiểm thử cần chạy:**
   - JUnit mới cho Login Lockout (429), Question/Exam Answer Hiding, `DangNhapController` Session, Auto-submit / empty submission.
   - Toàn bộ JUnit suite hiện tại + kiểm tra khởi động Spring Boot với env var.

---

#### WP-3: Database & TOEIC Dataset
1. **Mục tiêu:** Nâng cấp cấu trúc 8 bảng hiện tại theo hướng **additive migration an toàn** (không xóa dữ liệu) để hỗ trợ đầy đủ 4 kỹ năng TOEIC, Part/Topic/Level, bảo vệ lịch sử thi và cung cấp bộ dữ liệu mẫu tối thiểu 50 câu TOEIC.
2. **Danh sách nhiệm vụ:**
   - Mở rộng idempotent trong `gotoeic.sql` và đồng bộ `backend/src/test/resources/schema.sql`:
     - Bảng `parts` (`id`, `code`, `name`, `skill`, `description`, `default_question_count`) cho 7 Part L&R (+ hỗ trợ gắn nhóm Speaking/Writing).
     - Bổ sung cột `exams.is_public` (default `TRUE`), `exams.created_by`.
     - Bổ sung cột `users.reset_token`, `users.reset_token_expires_at`.
     - Bổ sung cột `exam_results.exam_type` (`MOCK`/`PRACTICE`), `status` (`IN_PROGRESS`/`SUBMITTED`), `started_at`, `duration_seconds`, `part`, `topic_id`, `level_id`.
     - Bổ sung cột `user_exam_details.is_flagged`, `response_text`, `audio_response_url`.
     - Chuẩn hóa bảng `questions` hỗ trợ 4 kỹ năng thực sự: cho phép `option_c`/`option_d`/`correct_answer` phù hợp cả Part 2 (3 đáp án A–C) và Speaking/Writing (`question_type`, `sample_answer TEXT`, `time_note VARCHAR(255)`, `keywords VARCHAR(255)` thay cho nhồi text vào `optionA..C`).
   - Bảo vệ toàn vẹn dữ liệu trong DAO/Controller: chặn xóa `questions` đang nằm trong `exams_questions` hoặc `user_exam_details`; chặn xóa hoặc sửa danh sách câu hỏi của `exams` đã có `exam_results` (chỉ cho chuyển `is_public = false`).
   - Tạo script nạp bộ dữ liệu mẫu `Data_TOEIC_Mau.sql` (tối thiểu **50 câu hỏi** trải đều Part 1–7, Speaking, Writing, gắn Topic & Level, chia thành các đề thi thử & bộ luyện tập).
3. **Các chức năng liên quan:** Nền dữ liệu cho `WP-4`, `WP-5`, `WP-6`, `WP-7`; bảo vệ lịch sử thi (`UC-18`, `UC-19`).
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `gotoeic.sql` (nhận diện cả 2 biến thể `Full Test 01` + `ON CONFLICT`), thêm `docs/Data_TOEIC_Mau.sql` và bộ script PostgreSQL (`scripts/wp3_precheck_postgres.sql`, `scripts/wp3_remediate_postgres.sql`, `scripts/run_wp3_postgres_migration.ps1`)
   - `backend/src/test/resources/schema.sql`, `backend/src/test/resources/data.sql`
   - `backend/src/main/java/com/nhom5/toeicbackend/model/*.java`
   - `backend/src/main/java/com/nhom5/toeicbackend/dao/*.java`
5. **Kết quả đầu ra:** Schema CSDL đầy đủ cho toàn bộ 21 Use Cases và 4 kỹ năng TOEIC; dữ liệu mẫu >= 50 câu sẵn sàng; không phá dữ liệu cũ khi chạy lặp lại.
6. **Tiêu chí nghiệm thu:**
   - Chạy pre-check -> backup -> transaction remediation (`-ApplyRemediation`) -> `gotoeic.sql` + `Data_TOEIC_Mau.sql` lặp lại 2 lần trên PostgreSQL không lỗi (`ON_ERROR_STOP=1`), snapshot Run 1 = Run 2, zero orphan FK/trùng lặp, có >= 50 câu hỏi đa Part/Topic/Level.
   - Kiểm tra xóa đề/câu hỏi đã có lượt thi bị chặn với thông báo nghiệp vụ rõ ràng (`409` / `400`).
7. **Các bài kiểm thử cần chạy:**
   - Toàn bộ JUnit suite trên H2 `schema.sql` mới + test ràng buộc không xóa đề/câu hỏi đã thi.
   - Chạy script SQL trực tiếp trên PostgreSQL để xác thực cú pháp & ràng buộc.

---

### PHASE 2 – STUDENT FEATURES

#### WP-4: Account & Profile
1. **Mục tiêu:** Hoàn thiện đầy đủ các nghiệp vụ tài khoản phía Sinh viên (Hồ sơ cá nhân, Đổi mật khẩu, Quên mật khẩu, Đặt lại mật khẩu, Quản lý phiên) đồng bộ FE React – BE – DB.
2. **Danh sách nhiệm vụ:**
   - Thống nhất chuẩn độ dài mật khẩu (`>= 8` ký tự theo UC 3.2.4, 3.2.5, 3.2.14, cập nhật React validation & BE validation).
   - Backend API:
     - `GET /api/auth/profile` & `PUT /api/auth/profile` (cập nhật `full_name`, khóa sửa `email`).
     - `POST /api/auth/change-password` (kiểm tra `currentPassword` bằng BCrypt, kiểm tra mật khẩu mới không trùng mật khẩu cũ, xác nhận khớp).
     - `POST /api/auth/forgot-password` & `POST /api/auth/reset-password` (sinh token hết hạn 15 phút dùng 1 lần, gửi email via SMTP hoặc log/trả cấu hình demo minh bạch khi chưa có mail server).
   - React UI (`frontend/src/pages/`): Hoàn thiện `/profile` (chỉnh sửa tên + đổi mật khẩu có gọi API thật), `/forgot-password`, `/reset-password/:token` (hoặc query `?token=`), hộp thoại xác nhận Đăng xuất (UC-15), hiển thị thông báo phiên hết hạn từ API Client.
3. **Các chức năng liên quan:** `UC-01`, `UC-04`, `UC-05`, `UC-13`, `UC-14`, `UC-15`.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `backend/pom.xml` (thêm `spring-boot-starter-mail` nếu bật SMTP)
   - `backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java`
   - `backend/src/main/java/com/nhom5/toeicbackend/service/DangNhapService*.java`
   - `backend/src/main/java/com/nhom5/toeicbackend/dao/UserDAO*.java`
   - `frontend/src/pages/ProfilePage.jsx`, `ForgotPasswordPage.jsx`, `ResetPasswordPage.jsx`, `AuthContext.jsx`
5. **Kết quả đầu ra:** Tài khoản sinh viên có thể sửa hồ sơ, đổi mật khẩu, quên/đặt lại mật khẩu token 15 phút lưu thật trong PostgreSQL.
6. **Tiêu chí nghiệm thu:**
   - Đổi tên/mật khẩu xong F5 vẫn giữ thông tin mới; mật khẩu cũ không còn đăng nhập được.
   - Token đặt lại mật khẩu hết hạn sau 15 phút hoặc dùng lần thứ 2 đều bị từ chối.
7. **Các bài kiểm thử cần chạy:**
   - JUnit mới cho Profile, Change Password, Forgot/Reset Password (bao gồm token hết hạn & dùng lại).
   - Test thủ công/UI flow trên React.

---

#### WP-5: Student Learning & Exam
1. **Mục tiêu:** Hoàn thiện toàn bộ luồng học tập, thi thử 4 kỹ năng (Listening, Speaking, Reading, Writing), chấm điểm, xem lại chi tiết lịch sử, thống kê cá nhân và bảng xếp hạng Top 10 trên ReactJS & Spring Boot.
2. **Danh sách nhiệm vụ:**
   - **Tìm kiếm & Luyện tập (`UC-03`, `UC-06`, `UC-07`):**
     - Backend API: `GET /api/categories/public` (`parts`, `topics`, `levels`), `GET /api/search?keyword=...` (Đề công khai, Chủ đề, Câu hỏi không đáp án), `POST /api/practice/start` (lấy N câu ngẫu nhiên theo Part/Topic/Level, không giới hạn thời gian).
     - React UI `/practice`: cho chọn Part/Chủ đề/Mức độ/Số câu -> vào làm bài luyện tập không đếm giờ, đánh dấu xem lại, xác nhận thoát bỏ bài.
   - **Thi thử 4 kỹ năng & Nộp bài (`UC-08`, `UC-09`):**
     - Backend: `POST /api/exam/{id}/start` (lưu `started_at`, `IN_PROGRESS` để đối chiếu đồng hồ máy chủ khi nộp), lưu nháp/gắn cờ, hỗ trợ tự động nộp khi hết giờ, mở rộng nộp bài lưu thêm `response_text` (Writing) và `audio_response_url` / audio upload (Speaking), tính thống kê theo từng Part khi trả kết quả.
     - React Phòng thi: Next/Prev câu + Palette theo Part; Listening phát `<audio controls>` thật & hiển thị `<img>`; Reading split-screen đoạn văn + câu hỏi; Speaking dùng trình duyệt `MediaRecorder` ghi âm + nghe lại bản thu thật (kèm thông báo rõ nếu trình duyệt chưa cấp quyền mic); Writing textarea đếm từ thực + lưu văn bản; Modal xác nhận nộp bài có đếm câu đã làm/chưa làm/gắn cờ & bảng theo Part.
   - **Xem lại đáp án & Lịch sử chi tiết (`UC-10`, `UC-11`):**
     - Backend: `GET /api/history` hỗ trợ lọc `examType` (`MOCK`/`PRACTICE`) & phân trang; `GET /api/history/{id}/details` đọc từ `user_exam_details` join `questions`.
     - React UI: Trang chi tiết kết quả với bộ lọc `Tất cả / Câu sai / Câu bỏ trống / Câu đánh dấu`, hiện `"Chưa có lời giải cho câu hỏi này"` khi thiếu giải thích; trang Lịch sử mở lại được chi tiết từng câu của mọi lần thi cũ.
   - **Thống kê cá nhân & Leaderboard (`UC-12` + Tuần 5):**
     - Backend: `GET /api/stats/users/{id}?range=7d|30d|all` (điểm cao nhất, TB, chuỗi điểm theo thời gian, tỷ lệ đúng từng Part, Part yếu nhất) và `GET /api/leaderboard` (Top 10 học viên).
     - React UI `/progress` (Chart.js / `react-chartjs-2` hoặc thư viện biểu đồ tương thích React) & `/leaderboard` (Top 10), nối Hero Quick-Quiz với câu hỏi thật từ DB.
3. **Các chức năng liên quan:** `UC-03`, `UC-06`, `UC-07`, `UC-08`, `UC-09`, `UC-10`, `UC-11`, `UC-12`, 4 kỹ năng TOEIC, Leaderboard.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `backend/src/main/java/com/nhom5/toeicbackend/controller/` (`ExamController`, `NopBaiController`, `ExamResultController`, thêm `PracticeController`, `CategoryController`, `StatsController`)
   - `backend/src/main/java/com/nhom5/toeicbackend/service/` & `dao/` tương ứng
   - `frontend/package.json` (thêm `chart.js` / `react-chartjs-2` nếu dùng cho biểu đồ)
   - `frontend/src/pages/` (`PracticePage.jsx`, `ExamRoomPage.jsx`, `ResultPage.jsx`, `HistoryPage.jsx`, `ReviewPage.jsx`, `ProgressPage.jsx`, `LeaderboardPage.jsx`)
5. **Kết quả đầu ra:** Trải nghiệm học & thi thử 4 kỹ năng hoàn chỉnh dữ liệu thật trên ReactJS từ đầu đến cuối.
6. **Tiêu chí nghiệm thu:**
   - Luyện tập Part/Topic/Level ra đúng câu hỏi ngẫu nhiên, nộp bài lưu vào Lịch sử loại `PRACTICE`.
   - Đề Listening có audio phát được, Part 7 split-screen, Speaking ghi âm & phát lại thật, Writing lưu bài viết trong DB, nộp tự động khi hết giờ đối chiếu đồng hồ server.
   - Xem lại từ Lịch sử hiển thị đúng từng câu với bộ lọc Sai/Trống/Đánh dấu; biểu đồ Tiến độ & Bảng xếp hạng Top 10 hiển thị số thật từ DB.
7. **Các bài kiểm thử cần chạy:**
   - JUnit mới: `PracticeControllerTest`, `StudentStatsAndLeaderboardTest`, mở rộng `NopBaiApiTest` & `ExamResultControllerTest` (`user_exam_details`, lọc lịch sử, tính giờ server).
   - E2E trên React UI cho toàn bộ luồng Sinh viên.

---

### PHASE 3 – ADMIN FEATURES

#### WP-6: Admin Management
1. **Mục tiêu:** Hoàn thiện toàn bộ nghiệp vụ quản trị thực tế trên React Admin Console: Quản lý người dùng, Quản lý danh mục (Part/Topic/Level), Quản lý ngân hàng câu hỏi kèm Upload Audio/Ảnh, Quản lý đề thi và Chọn câu hỏi khi tạo/sửa đề.
2. **Danh sách nhiệm vụ:**
   - **Quản lý Tài khoản & Phân quyền (`UC-16`):**
     - Backend `UserController` (`/api/users` được bảo vệ bởi `AdminInterceptor`): tìm kiếm tên/email, phân trang, tạo mới, sửa họ tên/vai trò, khóa/mở khóa `is_active` (chặn Admin tự khóa hoặc đổi vai trò tài khoản đang đăng nhập).
     - React UI `/admin/users`: bảng dữ liệu thật, modal Thêm/Sửa user, nút Khóa/Mở khóa có hộp thoại xác nhận.
   - **Quản lý Danh mục (`UC-17`):**
     - Backend `CategoryController`: CRUD `/api/parts` (giới hạn tối đa 7 Part tiêu chuẩn), `/api/topics`, `/api/levels` (kiểm tra trùng tên, chặn xóa khi đang gắn với câu hỏi hoặc bài thi).
     - React UI `/admin/categories`: 3 tab `Part`, `Chủ đề`, `Mức độ` CRUD trực tiếp.
   - **Ngân hàng Câu hỏi & Upload Audio/Image (`UC-19`):**
     - Backend `UploadController` (`POST /api/admin/upload` nhận `.mp3`, `.jpg`, `.png`, trả về URL nội bộ, phục vụ qua resource handler an toàn).
     - Nâng cấp `QuestionController`: phân trang & lọc đa tiêu chí (`part`, `topicId`, `levelId`, `examId`, `search`); hỗ trợ Part 2 (3 đáp án A–C), Speaking/Writing tách trường riêng, validate file âm thanh cho Part 1–4 nếu yêu cầu, chặn xóa nếu đang được dùng trong đề/lịch sử.
     - React UI `/admin/questions`: bảng phân trang + lọc kết hợp, modal Thêm/Sửa hỗ trợ 4 kỹ năng + Upload/Preview Audio & Ảnh + chọn Topic/Level + Live Preview.
   - **Quản lý Đề thi & Chọn câu hỏi vào đề (`UC-18`):**
     - Backend `ExamController`: thêm API gán/sắp xếp câu hỏi từ Ngân hàng câu hỏi vào đề (`PUT /api/exams/{id}/questions`), bật/tắt `is_public`, cảnh báo số câu Part chưa chuẩn 200 câu, chặn sửa bộ câu hỏi & chặn xóa nếu đề đã có `exam_results`.
     - React UI `/admin/exams`: wizard/modal chọn câu hỏi theo từng Part từ ngân hàng câu hỏi, xem chi tiết đề có hiện đáp án đúng (dành riêng cho Admin).
3. **Các chức năng liên quan:** `UC-16`, `UC-17`, `UC-18`, `UC-19`.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `backend/src/main/java/com/nhom5/toeicbackend/controller/` (`UserController`, `CategoryController`, `UploadController`, `QuestionController`, `ExamController`)
   - `backend/src/main/java/com/nhom5/toeicbackend/dao/` & `config/WebConfig.java`
   - `frontend/src/pages/admin/` (`AdminUsersPage.jsx`, `AdminCategoriesPage.jsx`, `AdminQuestionsPage.jsx`, `AdminExamsPage.jsx`, `ExamQuestionPickerModal.jsx`)
5. **Kết quả đầu ra:** Bộ công cụ quản trị CRUD đầy đủ trên React cho User, Danh mục, Câu hỏi 4 kỹ năng (có Upload Audio/Ảnh) và Tạo/Chọn câu hỏi cho Đề thi.
6. **Tiêu chí nghiệm thu:**
   - Tạo user mới / khóa tài khoản / chống tự khóa hoạt động đúng; CRUD Topic/Level/Part chặn xóa khi đang sử dụng.
   - Upload file `.mp3` và `.png` gắn vào câu hỏi nghe Part 1/Part 2 và phát lại được ngay ở Preview & Phòng thi.
   - Tạo đề thi chọn được nhiều câu hỏi theo Part, hiển thị đúng số lượng và khóa xóa đề đã có sinh viên làm bài.
7. **Các bài kiểm thử cần chạy:**
   - JUnit mới: `UserManagementTest`, `CategoryCrudTest`, `UploadControllerTest`, mở rộng `AdminCrudTest` (`exams/{id}/questions`, lock guard khi đã có bài thi).

---

#### WP-7: Analytics & Data Import/Export
1. **Mục tiêu:** Hoàn thiện Dashboard phân tích số liệu thật cho Admin (biểu đồ phổ điểm, lượt nộp gần đây, thống kê người dùng) và chức năng Nhập/Xuất dữ liệu hàng loạt qua Excel `.xlsx` và CSV.
2. **Danh sách nhiệm vụ:**
   - **Thống kê Admin nâng cao (`UC-21`):**
     - Backend `StatsController` / `ThongKeController`: `GET /api/stats` (hỗ trợ lọc `fromDate`–`toDate`, báo lỗi 400 nếu khoảng ngày sai): tổng user, đề thi, câu hỏi, tổng lượt nộp đã submit, điểm TB, phổ điểm 4 mức, lượt nộp theo ngày, điểm TB từng đề, tỷ lệ đúng theo Part, top đề thi nhiều lượt nhất, 10 lượt nộp bài gần nhất, thống kê theo người dùng.
     - React UI `/admin` (Dashboard): biểu đồ **Chart.js** (lượt thi theo ngày, phổ điểm, tỷ lệ đúng theo Part), bảng lịch sử nộp bài gần đây thật, bộ lọc thời gian & nút Xuất báo cáo.
   - **Nhập / Xuất Excel & CSV (`UC-20`, `UC-21`):**
     - Thêm `org.apache.poi:poi-ooxml` vào `backend/pom.xml`.
     - Backend `ExcelController` + `ExcelService`:
       - `GET /api/admin/questions/template`: tải file `.xlsx` mẫu.
       - `POST /api/admin/questions/import`: đọc `.xlsx` (tối đa 1000 dòng, đối chiếu Part/Topic/Level, bỏ qua & ghi nhận lỗi từng dòng, trả tổng kết).
       - `GET /api/admin/questions/export` & `GET /api/admin/questions/export-csv`: xuất ngân hàng câu hỏi theo bộ lọc.
       - `GET /api/admin/results/export-csv` & `GET /api/admin/reports/export`: xuất bảng điểm sinh viên (CSV) và báo cáo Dashboard (`.xlsx`).
     - React UI `/admin/import-export`: Kéo thả file `.xlsx`, hiển thị báo cáo dòng thành công/dòng lỗi chi tiết, các nút tải file mẫu / xuất Excel / xuất CSV hoạt động thật.
3. **Các chức năng liên quan:** `UC-20`, `UC-21`, Bug `#17`.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `backend/pom.xml`
   - `backend/src/main/java/com/nhom5/toeicbackend/controller/` (`ThongKeController`, `StatsController`, `ExcelController`)
   - `backend/src/main/java/com/nhom5/toeicbackend/service/` (`StatsService`, `ExcelService`)
   - `backend/src/main/java/com/nhom5/toeicbackend/dao/ThongKeDAOImpl.java`
   - `frontend/src/pages/admin/` (`AdminDashboardPage.jsx`, `AdminImportExportPage.jsx`)
5. **Kết quả đầu ra:** Dashboard Admin cập nhật biểu đồ thời gian thực từ DB và Import/Export Excel `.xlsx` / CSV hoạt động trơn tru.
6. **Tiêu chí nghiệm thu:**
   - Phổ điểm, biểu đồ ngày/Part và bảng lịch sử nộp gần đây đổi đúng khi sinh viên vừa nộp bài.
   - Nhập file `.xlsx` có lẫn dòng đúng và dòng sai -> import đúng dòng hợp lệ và trả về danh sách dòng lỗi kèm lý do; vượt 1000 dòng bị từ chối.
   - Tải xuống file Excel/CSV mở đúng định dạng tiếng Việt UTF-8.
7. **Các bài kiểm thử cần chạy:**
   - JUnit mới: `StatsAnalyticsTest`, `ExcelImportExportTest` (template, import lỗi từng dòng, quá 1000 dòng, export rỗng/đầy đủ, CSV).

---

### PHASE 4 – TESTING & DELIVERY

#### WP-8: Quality Assurance & Deployment
1. **Mục tiêu:** Đảm bảo chất lượng toàn diện (Unit, Integration, E2E, React build/test, Responsive, PostgreSQL thực tế), đồng bộ 100% tài liệu API/Postman/Báo cáo và sẵn sàng Deploy/Demo.
2. **Danh sách nhiệm vụ:**
   - **Unit & Integration Test:** Cấu hình sẵn Surefire agent trong `backend/pom.xml` (loại bỏ lỗi dynamic attach Mockito trên JDK 21), rà soát toàn bộ JUnit suite (WP-1..WP-7) đạt 100% pass với `mvnw clean test`.
   - **Website Frontend Verification (Desktop Web Only):** Kiểm tra build production `npm run build` trong `frontend/`, test kiểm thử giao diện/luồng React (Chrome/Microsoft Edge trên Windows 11) cho cả Guest, Student, Admin. **Không yêu cầu build/test ứng dụng di động (Android/iOS/React Native/Expo) hay thiết bị di động vật lý.**
   - **Kiểm thử PostgreSQL & E2E thực tế:** Chạy `gotoeic.sql` + `Data_TOEIC_Mau.sql` trên PostgreSQL 18 thật, khởi chạy Spring Boot phục vụ React bundle từ `backend/src/main/resources/static/` trên `http://localhost:8080`, test toàn bộ 21 Use Cases.
   - **Kiểm thử Responsive Web:** Xác minh giao diện Website React qua Chrome DevTools (PC 1440px, cửa sổ thu gọn 768px/375px nếu cần cho giao diện web).
   - **Đồng bộ Tài liệu:** Cập nhật `OpenApiConfig.java`, xuất lại `docs/openapi.json`, sửa & mở rộng `docs/GoToeic.postman_collection.json` chạy pass 100% trên Postman Collection Runner, cập nhật `docs/KIEM_THU.md` và `README.md` (ghi rõ kiến trúc ReactJS + Spring Boot + PostgreSQL, cách build FE vào BE, biến môi trường, tài khoản demo).
   - **Deploy & Demo Package:** Chuẩn bị `application-prod.properties`, Dockerfile / script khởi chạy demo (build React -> `mvnw package` -> `java -jar`).
3. **Các chức năng liên quan:** Toàn hệ thống GoToeic.
4. **File/thư mục dự kiến cần chỉnh sửa:**
   - `backend/pom.xml`, `backend/src/main/resources/application-prod.properties`
   - `backend/src/test/java/com/nhom5/toeicbackend/*Test.java`
   - `frontend/package.json`, test/lint scripts
   - `docs/openapi.json`, `docs/GoToeic.postman_collection.json`, `docs/KIEM_THU.md`, `README.md`
5. **Kết quả đầu ra:** Sản phẩm GoToeic hoàn chỉnh với Frontend ReactJS + Backend Spring Boot + PostgreSQL đã kiểm thử E2E, tài liệu API khớp code và sẵn sàng bảo vệ/deploy.
6. **Tiêu chí nghiệm thu:**
   - `.\mvnw.cmd clean test` (không cần cờ workaround) pass 100%; `npm run build` pass 100%; `.\mvnw.cmd package -DskipTests` tạo `.jar` chạy độc lập phục vụ cả React UI lẫn API trên cổng 8080.
   - Postman Collection Runner chạy toàn bộ luồng từ đầu đến cuối Pass 100%.
   - Toàn bộ 21 Use Cases chạy ổn định trên dữ liệu PostgreSQL thật và giao diện Responsive không lỗi console.
7. **Các bài kiểm thử cần chạy:**
   - Full Maven JUnit/Integration suite (`mvnw clean test`).
   - React Frontend build & component/flow verification (`npm run build`, vitest/E2E).
   - Postman Collection Runner trên server kết nối PostgreSQL thật.
   - **Kiểm thử Website trên Windows 11:** Google Chrome, Microsoft Edge và Chrome DevTools responsive (Web-only, không yêu cầu thiết bị di động vật lý).
