# MANUAL QA TEST CASES – GOTOEIC WEBSITE (TESTER HANDOFF)

> **Hướng dẫn cho Tester:**
> - Thực hiện theo thứ tự khuyến nghị trong [QA_TEST_PLAN.md](QA_TEST_PLAN.md) trên **database QA riêng (`toeic_web_qa`)** — **TUYỆT ĐỐI KHÔNG** chạy thao tác ghi lên database phát triển `toeic_web_db`.
> - **Cơ cấu 52 Test Cases:** **`50` Bắt buộc (`Có`)** [`26` Critical, `20` High, `4` Medium] + **`1` Điều kiện (`Khi có SMTP`: `TC-AUTH-10`)** + **`1` Khuyến nghị (`Khuyến nghị`: `TC-UI-07`)**.
> - Toàn bộ test case dưới đây khởi tạo ở trạng thái **`NOT RUN`**. Không tự điền kết quả trước khi tự tay kiểm tra trên trình duyệt/Postman thật.
> - **Cảnh báo bảo mật:** Không dán mật khẩu thật, `JSESSIONID` cookie, `X-CSRF-TOKEN` hoặc thông tin SMTP thật vào cột Actual Result / ảnh chụp chia sẻ công khai.
> - **Cảnh báo dữ liệu:** Tuyệt đối không sửa/ẩn/xóa `GOTOEIC_MOCK_TEST_01`. Các phép thử thêm/sửa/xóa ở Admin chỉ thao tác trên dữ liệu tạo mới mang tiền tố `QA_`.

---

## Phần 1 – Bảng Tổng hợp Theo dõi Tiến độ (Master Tracker)

| Test Case ID | WP | Feature | Priority | Bắt buộc | Status | Tester | Date | Defect ID |
|---|---|---|---|---|---|---|---|---|
| **TC-AUTH-01** | WP-2/4 | Đăng ký tài khoản mới hợp lệ | Critical | Có | NOT RUN | | | |
| **TC-AUTH-02** | WP-2/4 | Chặn đăng ký trùng email & mật khẩu < 8 ký tự | High | Có | NOT RUN | | | |
| **TC-AUTH-03** | WP-2 | Đăng nhập đúng & duy trì phiên qua F5 | Critical | Có | NOT RUN | | | |
| **TC-AUTH-04** | WP-2 | Khóa brute-force 5 phút (HTTP 429) sau 3 lần sai | Critical | Có | NOT RUN | | | |
| **TC-AUTH-05** | WP-2 | Tài khoản `is_active = false` không đăng nhập được | High | Có | NOT RUN | | | |
| **TC-AUTH-06** | WP-4 | Đăng xuất & xác nhận ConfirmModal + thu hồi session | Critical | Có | NOT RUN | | | |
| **TC-AUTH-07** | WP-4 | Xem & cập nhật hồ sơ cá nhân (`/profile`) | High | Có | NOT RUN | | | |
| **TC-AUTH-08** | WP-4 | Đổi mật khẩu & làm mới Session/CSRF | High | Có | NOT RUN | | | |
| **TC-AUTH-09** | WP-4 | Quên & đặt lại mật khẩu (Dev Mode link / Anti-enumeration) | High | Có | NOT RUN | | | |
| **TC-AUTH-10** | WP-4B | Quên mật khẩu qua Gmail SMTP thật (tùy chọn môi trường) | Medium | Khi có SMTP | NOT RUN | | | |
| **TC-STU-01** | WP-1/5 | Trang chủ `/` hiển thị đề công khai, tìm kiếm & lọc | Critical | Có | NOT RUN | | | |
| **TC-STU-02** | WP-5/MT01 | Trang Intro đề thi `Mock Test 01` hiển thị 4 phần độc lập | Critical | Có | NOT RUN | | | |
| **TC-STU-03** | WP-5/MT01 | Làm bài Listening (Part 1–4): Audio, ảnh & che nội dung A/B/C/D | Critical | Có | NOT RUN | | | |
| **TC-STU-04** | WP-5/MT01 | Làm bài Reading (Part 5–7): Stimulus đoạn văn/nhiều đoạn & điều hướng câu | Critical | Có | NOT RUN | | | |
| **TC-STU-05** | WP-5/MT01 | Làm bài Speaking: Timer chuẩn bị/nói, thu âm micro & upload | Critical | Có | NOT RUN | | | |
| **TC-STU-06** | WP-5/MT01 | Làm bài Writing: Đếm từ, kiểm từ khóa & lưu nháp máy chủ | Critical | Có | NOT RUN | | | |
| **TC-STU-07** | WP-5 | Chế độ Practice: Lọc theo Part, Topic, Level & giới hạn câu | High | Có | NOT RUN | | | |
| **TC-STU-08** | WP-5 | Lưu nháp làm bài (`PUT /draft`) & khôi phục sau F5 | High | Có | NOT RUN | | | |
| **TC-STU-09** | WP-2/5 | Nộp bài, tự động nộp khi hết giờ & bảo vệ idempotency | Critical | Có | NOT RUN | | | |
| **TC-STU-10** | WP-5 | Màn hình Kết quả (`/result`): Điểm MCQ, quy đổi L/R, đáp án & transcript | Critical | Có | NOT RUN | | | |
| **TC-STU-11** | WP-5 | Lịch sử làm bài (`/history`): Lọc loại bài/kỹ năng & mở lại review chi tiết | Critical | Có | NOT RUN | | | |
| **TC-STU-12** | WP-5/8 | Tiến độ học tập (`/progress`): Tách điểm MCQ khỏi S&W & ghi chú WP-5 | Medium | Có | NOT RUN | | | |
| **TC-ADM-01** | WP-6.1/7.1 | Dashboard Admin (`/admin`): 5 KPI & 4 cụm biểu đồ Chart.js | Critical | Có | NOT RUN | | | |
| **TC-ADM-02** | WP-7.1 | Bộ lọc Analytics (`7D`, `30D`, `CUSTOM`, `skill`) & khoảng rỗng | High | Có | NOT RUN | | | |
| **TC-ADM-03** | WP-6.2 | Quản lý Người dùng (`/admin/users`): Search, filter, phân trang | High | Có | NOT RUN | | | |
| **TC-ADM-04** | WP-6.2 | Khóa/Mở khóa Student & chặn tự khóa Admin / Admin cuối | Critical | Có | NOT RUN | | | |
| **TC-ADM-05** | WP-6.3 | Quản lý Danh mục (`/admin/categories`): CRUD & chặn xóa `409` khi đang dùng | High | Có | NOT RUN | | | |
| **TC-ADM-06** | WP-6.3 | Stimulus & Media (`/admin/stimuli`, `/admin/media`): Đồng bộ tab & upload hợp lệ/từ chối file giả | High | Có | NOT RUN | | | |
| **TC-ADM-07** | WP-6.3 | Ngân hàng Câu hỏi (`/admin/questions`): Tạo/Sửa/Xóa câu `QA_` (Part 2, Part 7, S&W) & chặn xóa câu trong đề `409` | Critical | Có | NOT RUN | | | |
| **TC-ADM-08** | WP-6.4 | Tạo Đề thi mới (`QA_EXAM_01`) mặc định Bản nháp & cấu hình 4 Sections | Critical | Có | NOT RUN | | | |
| **TC-ADM-09** | WP-6.4 | Nhặt câu hỏi, sắp xếp thứ tự, Preview ẩn đáp án & Công khai đề | Critical | Có | NOT RUN | | | |
| **TC-ADM-10** | WP-6.4 | Bảo vệ `GOTOEIC_MOCK_TEST_01` & đề đã có lịch sử (`409`) | Critical | Có | NOT RUN | | | |
| **TC-ADM-11** | WP-7.2 | Import Excel `.xlsx`: Tải Template, Preview lỗi/hợp lệ (không ghi DB), Confirm `SKIP`/`REJECT` | Critical | Có | NOT RUN | | | |
| **TC-ADM-12** | WP-7.3 | Export Questions, Exams & Analytics (`.xlsx` & `.csv` UTF-8 BOM) | High | Có | NOT RUN | | | |
| **TC-SEC-01** | WP-2/6.1 | Phân quyền Guest & STUDENT truy cập `/admin/**` (Giao diện 403 + API 403) | Critical | Có | NOT RUN | | | |
| **TC-SEC-02** | WP-4A | Kiểm tra CSRF `X-CSRF-TOKEN` trên Postman (Thiếu/Sai -> 403, Hợp lệ -> 200) | Critical | Có | NOT RUN | | | |
| **TC-SEC-03** | WP-2 | Không lộ `correctAnswer` cho Guest/STUDENT trước khi nộp bài (UI & API) | Critical | Có | NOT RUN | | | |
| **TC-SEC-04** | WP-2/5 | Chống IDOR: Không xem được `/api/history`, `/recordings/{file}`, `/profile` của user khác | Critical | Có | NOT RUN | | | |
| **TC-SEC-05** | WP-6.4 | Chặn truy cập đề Private (`isPublic=false`) qua API học viên & link trực tiếp | Critical | Có | NOT RUN | | | |
| **TC-SEC-06** | WP-6.3/7.2 | Chặn upload giả mạo extension / MIME / magic-bytes & path traversal `..` | High | Có | NOT RUN | | | |
| **TC-SEC-07** | WP-7.3 | Chống CSV Formula Injection (`=cmd`, `+1+1`, `-2+3`, `@SUM`) khi mở trong Excel | High | Có | NOT RUN | | | |
| **TC-SEC-08** | WP-2/4 | Không lộ `password`, `resetToken`, `DB_PASSWORD`, `MAIL_PASSWORD` trong API/Console/Log | Critical | Có | NOT RUN | | | |
| **TC-SEC-09** | WP-2/3 | Chống SQL Injection tại ô tìm kiếm User / Question / Exam | High | Có | NOT RUN | | | |
| **TC-SEC-10** | WP-4A/8 | Chạy trọn bộ Postman Collection `GoToeic.postman_collection.json` | High | Có | NOT RUN | | | |
| **TC-UI-01** | WP-8.3 | Tương thích chéo Google Chrome & Microsoft Edge trên Desktop `1920px` & `1440px` | High | Có | NOT RUN | | | |
| **TC-UI-02** | WP-8.3 | Laptop `1366px`: Bố cục phòng thi, bảng Admin & biểu đồ Chart.js không tràn ngang | High | Có | NOT RUN | | | |
| **TC-UI-03** | WP-8.3 | Tablet `768px`: Sidebar Drawer Admin, Navbar & bảng scroll ngang mượt | High | Có | NOT RUN | | | |
| **TC-UI-04** | WP-8.3 | Mobile `390px` & `375px`: Menu hamburger, phòng thi, Audio, Speaking/Writing | High | Có | NOT RUN | | | |
| **TC-UI-05** | WP-1/8 | Kiểm tra trạng thái Loading, EmptyState, ErrorState & Retry | Medium | Có | NOT RUN | | | |
| **TC-UI-06** | WP-8.3 | Modal & ConfirmModal: Đóng bằng `X`/Hủy, khóa nút khi đang gửi (`loading`) | Medium | Có | NOT RUN | | | |
| **TC-UI-07** | WP-8.3 | Điều hướng bàn phím (`Tab`, `Enter`, Focus visible) trên form đăng nhập & phòng thi | Low | Khuyến nghị | NOT RUN | | | |
| **TC-UI-08** | WP-8.3 | Kiểm tra Code Splitting Network Tab (trang Guest `/` không tải chunk Admin/Chart.js) | Medium | Có | NOT RUN | | | |

---

## Phần 2 – Đặc tả chi tiết từng Test Case (Executable Steps)

### Nhóm A – AUTHENTICATION & ACCOUNT

#### TC-AUTH-01: Đăng ký tài khoản mới hợp lệ
- **Work Package:** WP-2 / WP-4 | **Feature:** Đăng ký Student | **Priority:** Critical
- **Preconditions:** Trình duyệt chưa đăng nhập (Guest). Backend (:8080) & PostgreSQL 18 đang chạy.
- **Test data:** Email chưa tồn tại (`qa_student_01@example.com`), Họ tên `QA Student One`, Mật khẩu hợp lệ `>= 8` ký tự (tự đặt khi test).
- **Steps:**
  1. Mở `http://localhost:8080/register`.
  2. Nhập Họ tên, Email, Mật khẩu (`>= 8` ký tự) và Xác nhận mật khẩu trùng khớp.
  3. Bấm **Đăng ký tài khoản**.
  4. Kiểm tra trong bảng `users` (PostgreSQL read-only) tài khoản mới có `role = 'STUDENT'`, `is_active = true`, cột `password` bắt đầu bằng `$2a$` / `$2b$` (BCrypt).
- **Expected result:** Hệ thống thông báo thành công, tự động đăng nhập (hoặc chuyển trạng thái đã đăng nhập Student trên Header), không trả trường `password` trong response JSON `/api/auth/login` hoặc `/api/auth/me`.
- **Actual result:** *(Để trống – Tester điền)*
- **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-02: Chặn đăng ký trùng email & validation mật khẩu yếu
- **Work Package:** WP-2 / WP-4 | **Feature:** Validation Đăng ký | **Priority:** High
- **Preconditions:** Email `qa_student_01@example.com` đã tồn tại từ `TC-AUTH-01`.
- **Test data:** Email trùng (thử viết hoa `QA_STUDENT_01@Example.com`), mật khẩu `123456` (6 ký tự).
- **Steps:**
  1. Mở `/register` ở phiên Guest.
  2. Thử nhập mật khẩu `< 8` ký tự -> bấm gửi.
  3. Sửa mật khẩu hợp lệ (`>= 8` ký tự), nhập email `QA_STUDENT_01@Example.com` -> bấm gửi.
- **Expected result:** Bước 2 bị chặn validation yêu cầu tối thiểu 8 ký tự. Bước 3 trả lỗi trùng email (HTTP 400), không tạo bản ghi thứ hai trong `users`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-03: Đăng nhập thành công & duy trì phiên sau F5
- **Work Package:** WP-2 | **Feature:** Login & Session Persistence | **Priority:** Critical
- **Preconditions:** Tài khoản Student đang `is_active = true`.
- **Test data:** Tài khoản tạo ở `TC-AUTH-01`.
- **Steps:**
  1. Mở `/login`, bật DevTools -> Network.
  2. Đăng nhập bằng Email + Mật khẩu hợp lệ.
  3. Nhấn phím **F5** (tải lại toàn bộ trang) tại `/` và tại `/profile`.
- **Expected result:** Request `POST /api/auth/login` kèm header `X-CSRF-TOKEN` trả HTTP `200`, trình duyệt nhận cookie `JSESSIONID` (`HttpOnly`, `SameSite=Lax`). Sau F5, `GET /api/auth/me` trả HTTP `200` và giao diện giữ nguyên trạng thái đã đăng nhập.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-04: Chống Brute-Force — Khóa tạm 5 phút sau 3 lần sai (HTTP 429)
- **Work Package:** WP-2 | **Feature:** Brute-Force Lockout | **Priority:** Critical
- **Preconditions:** Tạo một tài khoản thử `qa_locktest@example.com` không dùng ở các test khác để không làm gián đoạn tài khoản chính.
- **Test data:** Nhập sai mật khẩu 3 lần liên tiếp.
- **Steps:**
  1. Mở `/login`, đăng nhập `qa_locktest@example.com` với mật khẩu sai lần 1, lần 2 -> quan sát thông báo số lần còn lại.
  2. Nhập sai lần thứ 3.
  3. Ngay sau lần 3, thử đăng nhập lại với mật khẩu **ĐÚNG** của `qa_locktest@example.com`.
  4. Thử đăng nhập bằng tài khoản **khác** (`qa_student_01@example.com`) trong lúc tài khoản trên đang khóa.
  5. Chờ đủ 5 phút rồi đăng nhập lại đúng cho `qa_locktest@example.com`.
- **Expected result:** Lần 3 trả HTTP `429` thông báo tạm khóa 5 phút; đăng nhập đúng trong 5 phút vẫn trả `429`; tài khoản khác không bị ảnh hưởng; sau 5 phút đăng nhập đúng thành công `200` và bộ đếm `login_attempts` được reset.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-05: Tài khoản bị khóa quản trị (`is_active = false`) bị từ chối đăng nhập
- **Work Package:** WP-2 / WP-6.2 | **Feature:** Inactive Account Lock | **Priority:** High
- **Preconditions:** Dùng tài khoản `qa_locktest@example.com` đã hết khóa tạm, Admin khóa tài khoản này ở `/admin/users` (xem `TC-ADM-04`).
- **Test data:** Email & mật khẩu đúng của tài khoản vừa bị Admin khóa.
- **Steps:**
  1. Mở cửa sổ ẩn danh `/login`.
  2. Nhập email + mật khẩu đúng của tài khoản bị Admin khóa -> bấm Đăng nhập.
- **Expected result:** Server trả `401` kèm thông báo tài khoản đã bị khóa, không cấp session.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-06: Đăng xuất có ConfirmModal & thu hồi Session
- **Work Package:** WP-4 | **Feature:** Logout Confirmation | **Priority:** Critical
- **Preconditions:** Đã đăng nhập Student ở `/`.
- **Test data:** Phiên đăng nhập hiện tại.
- **Steps:**
  1. Bấm menu người dùng trên Header -> chọn **Đăng xuất**.
  2. Kiểm tra hộp thoại `ConfirmModal` xuất hiện -> bấm Hủy để xác nhận chưa đăng xuất.
  3. Bấm Đăng xuất lại -> bấm nút Xác nhận trong `ConfirmModal`.
  4. Truy cập trực tiếp `/history` hoặc nhấn nút Back trên trình duyệt.
- **Expected result:** `POST /api/auth/logout` trả `200`, xóa cookie `JSESSIONID` (`Max-Age=0`) và vô hiệu hóa session; truy cập `/history` sau đó tự điều hướng về `/login`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-07: Xem & cập nhật hồ sơ cá nhân (`/profile`)
- **Work Package:** WP-4 | **Feature:** Profile Update | **Priority:** High
- **Preconditions:** Đã đăng nhập `qa_student_01@example.com`.
- **Test data:** Đổi `fullName` thành `QA Student Updated`; thử gửi tên rỗng.
- **Steps:**
  1. Vào `/profile`.
  2. Xóa trắng ô Họ tên -> bấm Lưu -> kiểm tra báo lỗi validation.
  3. Nhập `QA Student Updated` -> bấm Lưu -> nhấn F5 tải lại trang.
- **Expected result:** Cập nhật thành công (`PUT /api/auth/profile`), toast thành công, tên trên Header và sau F5 đều hiển thị `QA Student Updated`. Role và email không bị phép giả mạo qua payload.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-08: Đổi mật khẩu & kiểm tra đăng nhập lại
- **Work Package:** WP-4 | **Feature:** Change Password | **Priority:** High
- **Preconditions:** Đã đăng nhập `qa_student_01@example.com`.
- **Test data:** Mật khẩu hiện tại, mật khẩu mới hợp lệ (`>= 8` ký tự).
- **Steps:**
  1. Tại `/profile`, phần Đổi mật khẩu: nhập sai mật khẩu hiện tại -> bấm Đổi mật khẩu.
  2. Nhập đúng mật khẩu hiện tại và mật khẩu mới (`< 8` ký tự) -> kiểm tra validation.
  3. Nhập đúng mật khẩu hiện tại và mật khẩu mới `>= 8` ký tự -> bấm Đổi mật khẩu.
  4. Đăng xuất, thử đăng nhập lại bằng mật khẩu cũ (phải thất bại), sau đó đăng nhập bằng mật khẩu mới (phải thành công).
- **Expected result:** Sai MK hiện tại báo lỗi validation/HTTP `400` (`AuthController.changePassword`); MK mới hợp lệ đổi thành công (`200`), tự động xoay `JSESSIONID` session ID & `X-CSRF-TOKEN`, MK cũ không còn dùng được.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-09: Quên & đặt lại mật khẩu (Dev Reset Link & Anti-User Enumeration)
- **Work Package:** WP-4 | **Feature:** Forgot/Reset Password | **Priority:** High
- **Preconditions:** Biết trạng thái `APP_AUTH_DEV_EXPOSE_RESET_LINK` trên Backend (khi test Dev có thể bật `true`, khi test Prod phải `false`).
- **Test data:** (a) Email hợp lệ `qa_student_01@example.com`; (b) Email không tồn tại `nobody_123@example.com`.
- **Steps:**
  1. Mở `/forgot-password`.
  2. Gửi yêu cầu với email không tồn tại -> quan sát response trên UI & Network.
  3. Gửi yêu cầu với email `qa_student_01@example.com`.
  4. Nếu ở chế độ Dev có `resetUrl`, mở liên kết `/reset-password?token=...`, đặt mật khẩu mới (`>= 8` ký tự).
  5. Thử mở lại chính liên kết token đó thêm lần nữa (kiểm tra single-use).
- **Expected result:** Cả hai email đều nhận thông báo/status giống nhau (anti-enumeration); ở chế độ `APP_ENV=prod` tuyệt đối không có `resetUrl`/token trong response hay Backend console log; token đặt lại thành công chỉ dùng được **1 lần**, lần thứ 2 báo token không hợp lệ/đã dùng.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-AUTH-10: Gửi email đặt lại mật khẩu thực tế qua Gmail SMTP (WP-4B)
- **Work Package:** WP-4B | **Feature:** SMTP Mail Delivery | **Priority:** Medium
- **Preconditions:** Chủ dự án/DevOps thiết lập biến môi trường `APP_MAIL_ENABLED=true`, `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, `MAIL_USERNAME`, `MAIL_PASSWORD` (App Password) trên máy chạy thử. *(Bỏ qua và ghi BLOCKED/NOT RUN nếu chưa cấu hình SMTP thật).*
- **Test data:** Email Gmail thật đã đăng ký trong hệ thống.
- **Steps:**
  1. Khởi động Backend với biến SMTP hợp lệ.
  2. Vào `/forgot-password`, nhập email Gmail thật và bấm gửi.
  3. Kiểm tra Hộp thư đến / Spam trong Gmail -> bấm liên kết đặt lại mật khẩu -> đặt mật khẩu mới và đăng nhập.
- **Expected result:** Nhận được email HTML định dạng rõ ràng với link trỏ về `/reset-password?token=...`; không có raw token hay mật khẩu SMTP in ra console Backend; đặt lại mật khẩu và đăng nhập thành công.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

---

### Nhóm B – STUDENT LEARNING & 4-SKILL MOCK TEST 01

#### TC-STU-01: Trang chủ `/` hiển thị đề công khai, tìm kiếm & phân trang
- **Work Package:** WP-1 / WP-5 | **Feature:** Home & Exam List | **Priority:** Critical
- **Preconditions:** Có ít nhất `GOTOEIC_MOCK_TEST_01` (`is_public = true`). Nếu có đề nháp (`is_public = false`), không được xuất hiện ở đây.
- **Test data:** Từ khóa `"Mock Test"`, bộ lọc kỹ năng `Tất cả` / `Nghe & Đọc`.
- **Steps:**
  1. Mở `http://localhost:8080/` ở chế độ Guest.
  2. Quan sát Hero section, thẻ 4 kỹ năng, thanh tìm kiếm và danh sách đề.
  3. Nhập từ khóa `"Mock Test"` vào ô tìm kiếm -> kiểm tra debounce & kết quả.
- **Expected result:** Hiển thị `GoToeic – Mock Test 01` cùng tổng số câu (`219`) và thời lượng; không hiển thị bất kỳ đề Private (`is_public=false`) nào.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-02: Màn hình Intro `Mock Test 01` — 4 kỹ năng độc lập
- **Work Package:** WP-5 / MT01 | **Feature:** Exam Intro Overview | **Priority:** Critical
- **Preconditions:** Đã đăng nhập Student.
- **Test data:** `GOTOEIC_MOCK_TEST_01`.
- **Steps:**
  1. Tại trang chủ, bấm vào đề **GoToeic – Mock Test 01** (`/exams/{id}`).
  2. Kiểm tra thông tin 4 Section hiển thị ở màn hình Intro.
- **Expected result:** Hiển thị đủ 4 phần độc lập kèm số câu & thời lượng: Listening (`100` câu / `45` phút), Reading (`100` câu / `75` phút), Speaking (`11` nhiệm vụ / `20` phút), Writing (`8` nhiệm vụ / `60` phút), cùng tùy chọn Full Test và Practice.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-03: Listening (Part 1–4) — Ảnh, Audio & Che chữ A/B/C/D
- **Work Package:** WP-5 / MT01 | **Feature:** Listening Exam Flow | **Priority:** Critical
- **Preconditions:** Đang trong phòng thi chọn phần **Listening** của Mock Test 01.
- **Test data:** Câu Part 1 (câu 1–6), Part 2 (câu 7–31), Part 3 (câu 32–70), Part 4 (câu 71–100).
- **Steps:**
  1. Bắt đầu thi phần Listening.
  2. Kiểm tra câu Part 1: có ảnh hiển thị sắc nét, nút phát Audio hoạt động, 4 phương án chỉ hiện nhãn `A`, `B`, `C`, `D` (không lộ text/lời giải).
  3. Kiểm tra câu Part 2: chỉ hiện 3 nút `A`, `B`, `C`, không lộ nội dung câu hỏi/đáp án trong chế độ thi chuẩn.
  4. Chuyển sang Part 3 & Part 4: kiểm tra Stimulus audio chung hiển thị cho cụm 3 câu hỏi cùng lúc và chuyển câu mượt.
- **Expected result:** Tất cả ảnh/MP3 tải HTTP 200 từ `/media/mock01/...`, không gãy ảnh hay lỗi `404 audio`; chế độ che đáp án Part 1–2 hoạt động đúng; chọn đáp án cập nhật palette câu hỏi tức thì.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-04: Reading (Part 5–7) — Passage đơn/đa đoạn & Đánh dấu Flag
- **Work Package:** WP-5 / MT01 | **Feature:** Reading Exam Flow | **Priority:** Critical
- **Preconditions:** Chọn phần **Reading** của Mock Test 01.
- **Test data:** Part 5 (1 câu lẻ), Part 6 (đoạn có 4 chỗ trống), Part 7 (đoạn kép/ba đoạn).
- **Steps:**
  1. Bắt đầu thi phần Reading.
  2. Chuyển tới câu Part 5, chọn 1 đáp án và bấm **Đánh dấu xem lại (Flag)**.
  3. Chuyển tới Part 7 (ví dụ đoạn 2–3 văn bản/email/bảng biểu), cuộn đọc passage ở cột trái và trả lời các câu ở cột phải.
- **Expected result:** `StimulusCard` hiển thị rõ từng tài liệu trong `documents` / đoạn văn không mất chữ; Flag hiển thị dấu hiệu rõ trên bảng điều hướng câu; đồng hồ đếm ngược chạy chính xác.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-05: Speaking (11 Tasks) — Timer Chuẩn bị/Nói, Thu âm & Upload
- **Work Package:** WP-5 / MT01 | **Feature:** Speaking Recording & Upload | **Priority:** Critical
- **Preconditions:** Trình duyệt có quyền truy cập Microphone (hoặc kiểm thử từ chối quyền Micro ở bước phụ). Chọn phần **Speaking** của Mock Test 01.
- **Test data:** Task 1 (Read aloud), Task 3 (Describe picture), Task 10 (play limit 2 lần), Task 11 (Express opinion).
- **Steps:**
  1. Mở phần Speaking, chọn Task 1 -> bấm **Bắt đầu chuẩn bị**.
  2. Chờ hết thời gian chuẩn bị (hoặc bấm ghi âm ngay) -> nói 3–5 giây -> bấm Dừng thu âm.
  3. Nghe lại bản ghi vừa upload và kiểm tra Network request `POST /api/exam/speaking/upload-recording`.
  4. Chuyển tới Task 10: kiểm tra số lượt nghe đề tối đa đúng cấu hình (`playLimit = 2`).
- **Expected result:** Request upload trả HTTP `200` kèm `audioUrl` (`/api/media/recordings/...`); phát lại được audio đã lưu từ máy chủ; nếu từ chối quyền Micro UI hiển thị thông báo tiếng Việt rõ ràng không crash trang.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-06: Writing (8 Tasks) — Từ khóa, Đếm từ & Lưu nháp Máy chủ
- **Work Package:** WP-5 / MT01 | **Feature:** Writing Editor & Draft | **Priority:** Critical
- **Preconditions:** Chọn phần **Writing** của Mock Test 01.
- **Test data:** Task 1 (Sentence + 2 keywords), Task 6 (Email response), Task 8 (Opinion essay >= 300 từ).
- **Steps:**
  1. Tại Task 1, gõ câu chứa cả 2 từ khóa bắt buộc -> quan sát pill trạng thái từ khóa đổi màu xanh.
  2. Bấm **Lưu nháp bài viết** -> kiểm tra `POST /api/exam/writing/save-draft` HTTP `200` và bộ đếm số từ.
  3. Tại Task 8, nhập một đoạn văn ngắn và kiểm tra thanh tiến độ 300 từ.
- **Expected result:** Keyword highlighter nhận diện chính xác gốc từ, bộ đếm từ khớp số từ thực tế, lưu nháp máy chủ thành công kèm toast/nhãn thông báo.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-07: Chế độ Luyện tập tùy chọn (Practice Mode)
- **Work Package:** WP-5 | **Feature:** Practice Filter Mode | **Priority:** High
- **Preconditions:** Đang ở trang Intro Mock Test 01 (`/exams/{id}`).
- **Test data:** Chọn `Part 5` + `Part 7`, giới hạn `10` câu, tắt tính giờ (Untimed) -> sau đó thử bật giới hạn thời gian `10` phút.
- **Steps:**
  1. Chuyển sang cấu hình **Luyện tập tùy chọn (Practice)**.
  2. Tick `Part 5`, `Part 7`, chọn số câu `10` -> bấm **Bắt đầu luyện tập**.
  3. Kiểm tra danh sách câu hỏi và đồng hồ.
- **Expected result:** `POST /api/practice/start` trả về các câu khớp Part đã chọn, không cắt ngang cụm Stimulus (nếu chọn Part 7 đủ cụm), bộ đếm thời gian hoạt động đúng theo chế độ Timed/Untimed.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-08: Lưu tiến độ làm bài (`PUT /draft`) & Khôi phục sau F5
- **Work Package:** WP-5 | **Feature:** Exam Draft Resume | **Priority:** High
- **Preconditions:** Đang làm dở phần Reading Mock Test 01, đã chọn 3 đáp án và gắn Flag 1 câu.
- **Test data:** Chọn thêm 1 đáp án rồi chờ hoặc kích hoạt lưu nháp.
- **Steps:**
  1. Chọn đáp án cho câu 101–104 của phần Reading.
  2. Chờ tự lưu (`PUT /api/exam/{examId}/draft`) rồi nhấn **F5** hoặc thoát ra rồi vào lại đúng chế độ Reading của đề.
  3. Kiểm tra banner khôi phục bài làm dở -> bấm **Tiếp tục bài làm**.
- **Expected result:** Các đáp án, câu đánh dấu Flag, vị trí câu hiện tại và thời gian còn lại được khôi phục chính xác.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-09: Nộp bài, Chống nộp đúp (Frontend + Backend `submissionId` Idempotency) & Tự nộp khi hết giờ
- **Work Package:** WP-2 / WP-5 | **Feature:** Exam Submission & Idempotency | **Priority:** Critical
- **Preconditions:** Đã đăng nhập Student kết nối **`toeic_web_qa`**, làm xong một phần (ví dụ Practice 5 câu).
- **Test data:** Chọn một số đáp án đúng/sai, bỏ trống 1 câu; dùng Postman hoặc copy request payload từ DevTools (cùng `JSESSIONID`, `X-CSRF-TOKEN` và cùng `submissionId`) để test phát lại ở Phần B.
- **Steps:**
  1. **Phần A – Chặn click đúp trên Frontend (`ExamRoomPage`):** Bấm **Nộp bài** -> trên `ConfirmModal` bật Network Throttling `Slow 3G` rồi bấm liên tiếp nhiều lần nút **Xác nhận nộp bài**. Kiểm tra nút bị `disabled` (`loading=true`) và trình duyệt chỉ phát đi đúng **1** request `POST /api/exam/submit` kèm trường `submissionId` (dạng `sub_<examId>_<timestamp>_<random>`).
  2. **Phần B – Idempotency trên Backend (`NopBaiController` / `NopBaiServiceImpl` / DB `uq_exam_results_submission`):** Dùng Postman (hoặc DevTools Replay) gửi lại chính xác payload `POST /api/exam/submit` có **cùng giá trị `submissionId`** (kèm `X-CSRF-TOKEN` và `JSESSIONID` hợp lệ) vào `toeic_web_qa`. Sau đó chạy truy vấn `SELECT id, submission_id, score FROM exam_results WHERE submission_id = '<submissionId_vua_gui>';` trên `toeic_web_qa`.
  3. **Phần C – Tự động nộp khi hết giờ (`autoSubmit=true`):** Tạo 1 đề nháp `QA_` thời lượng 1 phút (trên `toeic_web_qa`), công khai tạm -> bắt đầu thi -> chờ đồng hồ đếm ngược về `00:00`.
- **Expected result:** Phần A chỉ gửi 1 request dù click liên tục. Phần B trả HTTP `200` kèm `"duplicateIgnored": true` và **trùng `resultId`** cũ; truy vấn `SELECT` trên `toeic_web_qa` xác nhận chỉ có **duy nhất 1 dòng** trong `exam_results` cho `submissionId` đó (không nhân đôi điểm/bản ghi). Phần C tự gọi `POST /api/exam/submit` với `autoSubmit: true` ngay cả khi chưa chọn đáp án nào và chuyển hướng sang `/result`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-10: Trang Kết quả (`/result`) — Hiển thị đáp án, Transcript & Lời giải
- **Work Package:** WP-5 | **Feature:** Result & Detailed Review | **Priority:** Critical
- **Preconditions:** Vừa hoàn thành `TC-STU-09`.
- **Test data:** Dữ liệu kết quả vừa nộp.
- **Steps:**
  1. Xem thẻ Tổng điểm, số câu đúng, breakdown theo từng Part và điểm Listening/Reading quy đổi (nếu có MCQ L/R).
  2. Bấm lọc **Câu sai** / **Câu đánh dấu (Flag)** / **Câu bỏ trống**.
  3. Mở rộng chi tiết từng câu: xem `correctAnswer`, giải thích tiếng Việt (`explanation`, `explanationDetail`), dịch nghĩa và transcript tiếng Anh/Việt (với Listening) hoặc bài mẫu/rubric (với S&W).
- **Expected result:** Đáp án đúng và giải thích chỉ hiển thị ở đây sau khi nộp bài; các bộ lọc chi tiết hoạt động đúng; phát lại được bản ghi Speaking nếu bài thi có Speaking.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-11: Lịch sử làm bài (`/history`) — Lọc & Mở lại chi tiết
- **Work Package:** WP-5 | **Feature:** History & Reopen Review | **Priority:** Critical
- **Preconditions:** Student đã có ít nhất 1 lần nộp bài ở `TC-STU-09`.
- **Test data:** Bộ lọc `MOCK` / `PRACTICE`, kỹ năng `READING` / `SPEAKING` / `ALL`.
- **Steps:**
  1. Vào `/history`.
  2. Thử đổi filter Loại bài và Kỹ năng.
  3. Bấm nút **Xem chi tiết** ở lượt nộp bài mới nhất -> xác nhận điều hướng tới `/result?resultId=...` rồi nhấn F5.
- **Expected result:** Hiển thị bản ghi mới nhất lên đầu; mở `/result?resultId=...` và F5 vẫn gọi `GET /api/history/{id}/details` tải đầy đủ chi tiết câu trả lời & lời giải.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-STU-12: Tiến độ học tập (`/progress`) — Tách điểm MCQ khỏi S&W
- **Work Package:** WP-5 / WP-8 | **Feature:** Personal Progress Fix (`DEF-002`) | **Priority:** Medium
- **Preconditions:** Student có cả 1 lần nộp bài Listening/Reading (có điểm MCQ) và 1 lần nộp bài Speaking hoặc Writing (không có điểm MCQ).
- **Test data:** Lịch sử thi thực tế của tài khoản Student.
- **Steps:**
  1. Vào `/progress`.
  2. Kiểm tra thẻ Điểm cao nhất / Điểm trung bình (thang 10) và số lượt nộp S&W.
- **Expected result:** Điểm trung bình MCQ thang 10 **không bị kéo tụt** bởi giá trị giữ chỗ `0.0` của bài Speaking/Writing; lượt nộp S&W được thống kê riêng rõ ràng; banner WP-5 thông báo trung thực phần Stats theo Part & Leaderboard Top 10 đang chờ API.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

---

### Nhóm C – ADMIN CONSOLE MANAGEMENT (KHÔNG SỬA `GOTOEIC_MOCK_TEST_01`)

#### TC-ADM-01: Admin Dashboard Analytics (`/admin`) — KPI & Chart.js
- **Work Package:** WP-6.1 / WP-7.1 | **Feature:** Analytics Dashboard | **Priority:** Critical
- **Preconditions:** Đăng nhập bằng tài khoản `ADMIN`.
- **Test data:** Mặc định preset `Toàn thời gian (ALL)`.
- **Steps:**
  1. Truy cập `/admin` (hoặc đăng nhập qua `/admin/login`).
  2. Kiểm tra tên, email, badge `ADMIN` ở thanh trên Header và Sidebar Admin đầy đủ 8 mục.
  3. Kiểm tra 5 thẻ KPI: Tài khoản, Đề thi, Ngân hàng câu hỏi (`>= 219`), Lượt nộp bài, Stimuli/Media (`42 / 73`).
  4. Kiểm tra 4 biểu đồ Chart.js: Doughnut 4 kỹ năng, Bar theo Part, Line/Bar xu hướng hoàn thành theo ngày, Bar phổ điểm MCQ `0–10`, cộng thêm 2 biểu đồ Listening/Reading `5–495` và thẻ Speaking/Writing.
- **Expected result:** Toàn bộ số liệu khớp PostgreSQL 18 (`Mock Test 01` + dữ liệu test vừa tạo), biểu đồ hiển thị đẹp, hover tooltip hoạt động, không có banner "Chờ API WP-7".
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-02: Lọc ngày (`7D`, `30D`, `CUSTOM`) & lọc kỹ năng trên Analytics Dashboard
- **Work Package:** WP-7.1 | **Feature:** Analytics Filters | **Priority:** High
- **Preconditions:** Đang ở `/admin` với quyền `ADMIN`.
- **Test data:** Chọn `7D`, `30D`, `CUSTOM` (`2020-01-01` -> `2020-01-10` khoảng trống), và thử nhập ngày bắt đầu > ngày kết thúc; thử lọc `LISTENING` / `SPEAKING`.
- **Steps:**
  1. Đổi preset sang `7D`, quan sát chỉ số thay đổi.
  2. Chọn `CUSTOM`, nhập khoảng ngày `2020-01-01` đến `2020-01-10` (không có lượt thi) -> bấm áp dụng.
  3. Nhập ngược ngày (`2026-12-10` đến `2026-12-01`) -> kiểm tra thông báo lỗi.
- **Expected result:** Khoảng trống hiển thị `EmptyState` trên biểu đồ & "Chưa có" / `Chưa có dữ liệu` (không hiện số `0` giả làm điểm trung bình); ngày ngược trả lỗi `400` gọn gàng.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-03: Quản lý Người dùng (`/admin/users`) — Tìm kiếm, Lọc & Phân trang
- **Work Package:** WP-6.2 | **Feature:** User Search/Filter/Pagination | **Priority:** High
- **Preconditions:** Đăng nhập `ADMIN`, vào `/admin/users`.
- **Test data:** Từ khóa `qa_student`, filter `Role=STUDENT`, `Status=Hoạt động`.
- **Steps:**
  1. Gõ `qa_student` vào ô tìm kiếm -> chờ 300ms.
  2. Lọc theo `Role = ADMIN`, sau đó `Role = STUDENT`.
  3. Bấm icon **Xem chi tiết** trên 1 tài khoản.
- **Expected result:** Danh sách cập nhật chính xác từ `GET /api/users`, modal chi tiết hiển thị ID, Email, Họ tên, Role, Trạng thái, Ngày tạo; tuyệt đối không hiện password hash hay reset token.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-04: Khóa / Mở khóa tài khoản & Bảo vệ Admin
- **Work Package:** WP-6.2 | **Feature:** User Activation Toggle & Safety | **Priority:** Critical
- **Preconditions:** Đang ở `/admin/users` (vẫn có tài khoản thử `qa_locktest@example.com` khác với Admin hiện tại).
- **Test data:** Tài khoản `qa_locktest@example.com` và chính tài khoản Admin đang đăng nhập.
- **Steps:**
  1. Tìm tài khoản Admin đang đăng nhập -> kiểm tra nút Khóa bị vô hiệu hóa (hoặc khi gọi API trả lỗi `400/409` chặn tự khóa).
  2. Tìm `qa_locktest@example.com` -> bấm **Khóa tài khoản** -> Xác nhận trên `ConfirmModal`.
  3. Thử đăng nhập `qa_locktest` (kết hợp `TC-AUTH-05`).
  4. Quay lại Admin bấm **Mở khóa tài khoản** cho `qa_locktest`.
- **Expected result:** Khóa/mở khóa cập nhật `is_active` ngay lập tức, badge trạng thái đổi màu chính xác, không cho phép tự khóa chính mình hoặc khóa Admin hoạt động cuối cùng.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-05: Danh mục Part, Topic & Level (`/admin/categories`)
- **Work Package:** WP-6.3 | **Feature:** Categories CRUD & 409 Protection | **Priority:** High
- **Preconditions:** Đăng nhập `ADMIN`, vào `/admin/categories`.
- **Test data:** Topic mới `QA Logistics & Supply Chain`, Level mới `QA Advanced Test`; Part 5 đang có câu hỏi gắn vào.
- **Steps:**
  1. Thêm Topic mới -> kiểm tra xuất hiện ở danh sách -> sửa mô tả -> sau đó xóa Topic chưa có câu hỏi (phải thành công).
  2. Thử xóa một Part/Topic/Level đang có câu hỏi sử dụng (ví dụ `Part 5` hoặc Topic đang gắn ở Mock Test 01).
- **Expected result:** Thêm/sửa/xóa bản ghi trống thành công; thử xóa danh mục đang được tham chiếu bị backend chặn HTTP `409 Conflict` và hiển thị thông báo rõ nguyên nhân.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-06: Stimulus & Media (`/admin/stimuli`, `/admin/media`) — Fix đồng bộ tab (`DEF-001`) & Upload
- **Work Package:** WP-6.3 / WP-8 | **Feature:** Stimulus & Media Management | **Priority:** High
- **Preconditions:** Chuẩn bị 1 ảnh `.png`/`.jpg` hợp lệ (< 1MB) và 1 tệp `.txt` đổi đuôi thành `.jpg` (test magic bytes). Không sửa/xóa 42 Stimuli & 73 Media của Mock Test 01.
- **Test data:** Stimulus mới `QA_STIM_01`, Media upload mới `QA_IMG_01`.
- **Steps:**
  1. Vào `/admin/stimuli`, sau đó điều hướng trực tiếp sang URL `/admin/media` -> kiểm tra `DEF-001` đã tự chuyển sang tab **Thư viện Media** hay chưa; rồi quay lại `/admin/stimuli`.
  2. Ở tab Media, thử upload tệp giả `.txt` đổi đuôi `.jpg` -> xác nhận bị từ chối.
  3. Upload ảnh `.jpg` thật -> lấy đường dẫn `/api/media/files/...` -> xem trước ảnh tải thành công.
  4. Tạo Stimulus mới `QA_STIM_01` gắn ảnh vừa upload -> thử xóa ảnh đó trong Media (phải bị chặn `409` vì đang được `QA_STIM_01` tham chiếu!).
- **Expected result:** Tab tự đồng bộ đúng route; tệp giả bị chặn `400`; ảnh thật hiển thị qua `/api/media/files/...` kèm header `X-Content-Type-Options: nosniff`; ảnh đang dùng bởi `QA_STIM_01` không xóa được cho đến khi gỡ khỏi Stimulus.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-07: Ngân hàng Câu hỏi (`/admin/questions`) — CRUD 4 Kỹ năng & Chống xóa nhầm
- **Work Package:** WP-6.3 | **Feature:** Question Bank CRUD | **Priority:** Critical
- **Preconditions:** Đăng nhập `ADMIN`, vào `/admin/questions`. Không sửa/xóa câu hỏi thuộc `GOTOEIC_MOCK_TEST_01`.
- **Test data:** Tạo mới 2 câu: `QA_Q_P2_01` (Listening `Part 2`, kiểm tra tự ẩn/không có D, đáp án A/B/C), `QA_Q_WRT_01` (Writing phi-MCQ).
- **Steps:**
  1. Bấm **Thêm câu hỏi**, chọn `Part 2` -> kiểm tra UI chỉ yêu cầu 3 phương án A/B/C và không cho chọn `D`. Lưu `QA_Q_P2_01`.
  2. Tạo câu Writing `QA_Q_WRT_01` có `sampleAnswer` & `rubric`, không có đáp án trắc nghiệm.
  3. Sửa `QA_Q_P2_01`, thêm giải thích chi tiết -> kiểm tra nội dung khác giữ nguyên không bị ghi đè mất.
  4. Sau bước `TC-ADM-09` (gắn câu này vào `QA_EXAM_01`), thử bấm Xóa trực tiếp `QA_Q_P2_01` -> xác nhận chặn `409`; chỉ xóa được sau khi gỡ khỏi đề nháp.
- **Expected result:** Lưu đúng cả 4 kỹ năng; S&W không đòi hỏi `correctAnswer`; câu đang thuộc đề bị bảo vệ `409`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-08: Tạo Đề thi mới (`QA_EXAM_01`) mặc định Bản nháp & Cấu hình Sections
- **Work Package:** WP-6.4 | **Feature:** Exam Creation & Sections | **Priority:** Critical
- **Preconditions:** Đã có các câu hỏi `QA_*` trong ngân hàng.
- **Test data:** Mã `QA_EXAM_01`, Tên `Đề kiểm thử QA 01`, thời gian `30` phút.
- **Steps:**
  1. Vào `/admin/exams` -> bấm **Biên soạn Đề thi mới**.
  2. Điền thông tin cơ bản -> Lưu đề.
  3. Kiểm tra trạng thái mặc định là **Bản nháp (`isPublic = false`)** và đề này **KHÔNG** xuất hiện ở trang chủ `/` cho Guest/Student.
  4. Bật cấu hình Section `Listening` (`10` phút) và `Writing` (`20` phút) -> Lưu Sections.
- **Expected result:** Đề được tạo là bản nháp, cấu hình Section lưu chuẩn vào `exam_sections`, bản nháp không rò rỉ ra trang chủ công khai.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-09: Nhặt câu hỏi vào Đề, Sắp xếp thứ tự, Xem trước ẩn đáp án & Công khai
- **Work Package:** WP-6.4 | **Feature:** Exam Composition & Visibility | **Priority:** Critical
- **Preconditions:** `QA_EXAM_01` đang ở trạng thái Bản nháp.
- **Test data:** Các câu hỏi `QA_Q_P2_01`, `QA_Q_WRT_01` vừa tạo.
- **Steps:**
  1. Trong Modal biên soạn của `QA_EXAM_01`, thử bấm **Công khai** khi đề chưa có câu hỏi nào -> xác nhận hệ thống chặn vì chưa đủ điều kiện.
  2. Chuyển sang tab **Chọn & Sắp xếp câu hỏi**, tìm và thêm `QA_Q_P2_01`, `QA_Q_WRT_01` vào đề, đảo thứ tự câu 2 lên đầu -> bấm **Lưu thứ tự**.
  3. Trên danh sách `/admin/exams`, bấm **Xem trước học viên (Preview)** -> xác nhận đề nháp xem được bởi Admin và **không hiển thị đáp án đúng** trên giao diện preview.
  4. Bấm **Công khai đề thi** -> mở trang chủ `/` ở tab khác -> xác nhận `QA_EXAM_01` xuất hiện.
- **Expected result:** Đồng bộ đúng `questionCount`, thứ tự câu hỏi lưu bền vững, preview an toàn ẩn đáp án đúng, bật/tắt công khai phản ánh ngay ra trang chủ.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-10: Bảo vệ `GOTOEIC_MOCK_TEST_01` & Đề đã có lịch sử nộp bài (`409`)
- **Work Package:** WP-6.4 | **Feature:** Mock Test 01 & History Protection | **Priority:** Critical
- **Preconditions:** Đang ở `/admin/exams`.
- **Test data:** `GOTOEIC_MOCK_TEST_01`, và `QA_EXAM_01` sau khi Student làm 1 bài thử trên `QA_EXAM_01`.
- **Steps:**
  1. Tại dòng `GoToeic – Mock Test 01` trên `/admin/exams`, kiểm tra trạng thái **Được bảo vệ**: các nút Chỉnh sửa cấu trúc / Ẩn công khai / Xóa phải bị khóa hoặc trả `409 Conflict` nếu gọi API.
  2. Cho Student làm & nộp 1 bài thử trên `QA_EXAM_01`.
  3. Quay lại Admin: thử **Xóa** `QA_EXAM_01` hoặc thử **gỡ câu hỏi** đã gắn khỏi `QA_EXAM_01`.
- **Expected result:** `GOTOEIC_MOCK_TEST_01` nguyên vẹn tuyệt đối; `QA_EXAM_01` sau khi có lịch sử thi bị chặn xóa / chặn thay đổi cấu trúc câu hỏi (HTTP `409`), chỉ cho phép chuyển sang trạng thái **Ẩn (`isPublic = false`)**.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-11: Import Excel `.xlsx` — Template, Preview Lỗi & Confirm Transaction
- **Work Package:** WP-7.2 | **Feature:** Excel Import Workflow | **Priority:** Critical
- **Preconditions:** Đăng nhập `ADMIN`, vào `/admin/import-export`, tab `Import Excel (.xlsx)`.
- **Test data:** File template tải về; (a) file sửa 1 dòng lỗi (nhập `option_d` cho `Part 2` hoặc dùng mã `MT01_TEST`); (b) file hợp lệ gồm 1 Stimulus `QA_STIM_XLS` + 2 câu mới `QA_XLS_01`, `QA_XLS_02` (nội dung tự viết); (c) thử upload lại cùng file ở chế độ `REJECT` và `SKIP`.
- **Steps:**
  1. Bấm **Tải Excel Template (.xlsx)** -> mở kiểm tra 4 sheet `Instructions`, `Questions`, `Stimuli`, `References`.
  2. Upload file (a) chứa dòng lỗi -> bấm **Kiểm tra & Xem trước** -> kiểm tra bảng lỗi chỉ đúng tên sheet, số dòng, tên cột; xác nhận nút **Xác nhận Import vào CSDL** bị khóa và DB chưa tăng câu nào.
  3. Upload file (b) hợp lệ -> bấm **Kiểm tra & Xem trước** -> kiểm tra số đếm Hợp lệ / Stimulus mới -> bấm **Xác nhận Import vào CSDL** qua `ConfirmModal`.
  4. Upload lại chính file (b) ở chế độ `REJECT` (bị chặn), sau đó đổi sang `SKIP` + thêm 1 câu mới `QA_XLS_03` -> confirm xem chỉ nhập 1 câu mới và giữ nguyên câu cũ.
- **Expected result:** Validation preview không ghi DB, chỉ rõ ô lỗi; Import confirm ghi đồng bộ Stimuli + Questions; file trùng xử lý chính xác theo `REJECT`/`SKIP`; kiểm tra `/admin/questions` thấy đủ câu mới đã gắn đúng Topic/Level/Stimulus.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-ADM-12: Export Dữ liệu `.xlsx` & `.csv` (Questions, Exams, Analytics)
- **Work Package:** WP-7.3 | **Feature:** Excel & CSV Export | **Priority:** High
- **Preconditions:** Đang ở `/admin/import-export`, tab `Export (.xlsx / .csv)`.
- **Test data:** Xuất Questions (lọc `skill=READING`), Xuất Exams, Xuất Analytics (`preset=ALL`).
- **Steps:**
  1. Chọn filter `skill = READING` ở Card 1 -> tải `.xlsx` và `.csv`.
  2. Mở file `.xlsx` Questions bằng Excel/LibreOffice: kiểm tra sheet `Questions` & sheet `Stimuli` tách riêng không lặp lại đoạn văn ở nhiều dòng.
  3. Bấm tải Exams `.xlsx` (kiểm tra 3 sheet `Exams`, `Exam_Sections`, `Exam_Questions`) và Analytics `.xlsx` (5 sheet) / `.csv` (bảng phẳng chuẩn UTF-8 tiếng Việt).
  4. Mở các file `.csv` bằng Excel trên Windows: xác nhận không lỗi font chữ tiếng Việt (nhờ UTF-8 BOM).
- **Expected result:** File tải về đúng tên, đúng định dạng, tiếng Việt hiển thị chuẩn trong Excel, số liệu Analytics xuất ra khớp 100% với Dashboard `/admin`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

---

### Nhóm D – SECURITY & POSTMAN COLLECTION TESTS

#### TC-SEC-01: Chặn Guest & STUDENT truy cập khu vực Admin (UI + API)
- **Work Package:** WP-2 / WP-6.1 | **Feature:** RBAC Authorization | **Priority:** Critical
- **Preconditions:** Có 1 tab Guest (Ẩn danh) và 1 tab đã đăng nhập `STUDENT`.
- **Test data:** URL `/admin`, `/admin/users`, `/admin/exams`; API `GET /api/admin/analytics/summary`, `GET /api/users`, `GET /api/admin/questions`, `POST /api/questions`.
- **Steps:**
  1. Ở tab Guest, truy cập `http://localhost:8080/admin` -> xác nhận điều hướng về trang đăng nhập.
  2. Ở tab Student, truy cập trực tiếp `http://localhost:8080/admin` và `http://localhost:8080/admin/questions`.
  3. Dùng DevTools Console hoặc Postman với session Cookie của Student gọi `GET http://localhost:8080/api/admin/analytics/summary` và `GET http://localhost:8080/api/users`.
- **Expected result:** Giao diện hiển thị màn hình chặn **HTTP 403 • Không có quyền truy cập** kèm nút quay về trang chủ; toàn bộ API Admin trả HTTP `403`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-02: Bảo vệ CSRF Synchronizer Token (`X-CSRF-TOKEN`)
- **Work Package:** WP-4A | **Feature:** CSRF Filter | **Priority:** Critical
- **Preconditions:** Mở Postman hoặc `curl`/Invoke-WebRequest.
- **Test data (Postman Request — sử dụng Folder `0. Security - CSRF Bootstrap` trên `toeic_web_qa`):**
  - Request A (`0.2` – Thiếu token): `POST http://localhost:8080/api/auth/login` | Header: `Content-Type: application/json` (KHÔNG gửi `X-CSRF-TOKEN`) | Body: `{"email":"<student_email>","password":"<password>"}`
  - Request B (`0.3` – Sai token): Thêm header `X-CSRF-TOKEN: invalid-csrf-token-123`
  - Request C (`0.1` + `1.2` – Hợp lệ): Chạy trước `GET http://localhost:8080/api/auth/csrf`, giữ cookie `JSESSIONID` + gắn `csrfToken` vào header `X-CSRF-TOKEN` rồi gửi `POST /api/auth/login`.
- **Steps:** Thực thi lần lượt `0.2`, `0.3`, rồi `0.1` -> `1.2` trong Postman (bật Cookie Jar tự động).
- **Expected result:** `0.2` & `0.3` đều bị `csrfProtectionFilter` chặn HTTP `403` (`"csrfError": true`); `0.1` -> `1.2` đi qua được tầng Filter và trả HTTP `200` (hoặc `401` nếu dùng sai mật khẩu). Tương tự mọi `POST`/`PUT`/`PATCH`/`DELETE` thuộc `/api/**` thiếu hoặc sai token đều trả `403`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-03: Không rò rỉ `correctAnswer` cho Guest & STUDENT trước khi nộp bài
- **Work Package:** WP-2 | **Feature:** Answer-Key Masking | **Priority:** Critical
- **Preconditions:** Mở DevTools -> tab Network trên trình duyệt Guest hoặc Student.
- **Test data:** `GET /api/exams/1` (hoặc ID Mock Test 01), `GET /api/exam/info/{id}`, `GET /api/questions`, `POST /api/practice/start`.
- **Steps:**
  1. Trong phiên Student, mở trang chủ rồi bấm xem chi tiết đề Mock Test 01, hoặc gọi các API trên bằng Postman với cookie Student.
  2. Kiểm tra JSON response của từng câu hỏi trong mảng `questions`.
- **Expected result:** Tuyệt đối **không có** trường `correctAnswer`, `correct_answer`, `explanation`, `explanationDetail`, `transcriptEn`, `sampleAnswer`, `rubric` trong JSON trả về cho Guest/Student trước khi nộp bài. Admin gọi `GET /api/admin/questions/paged` vẫn thấy đầy đủ.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-04: Chống IDOR (Không đọc/ghi dữ liệu người khác)
- **Work Package:** WP-2 / WP-5 | **Feature:** Ownership & IDOR | **Priority:** Critical
- **Preconditions:** Hai tài khoản Student trên `toeic_web_qa` (`User A` có `resultId` lịch sử & file recording riêng `spk_u...webm`; đăng nhập dưới quyền `User B` trong Postman/trình duyệt khác).
- **Test data (Postman dưới Cookie User B + `X-CSRF-TOKEN` của User B):**
  - `GET http://localhost:8080/api/history?userId=<ID_User_A>` (so sánh với `GET http://localhost:8080/api/history` — chỉ trả dữ liệu của `User B` trong `HttpSession`)
  - `GET http://localhost:8080/api/history/<resultId_User_A>/details`
  - `GET http://localhost:8080/api/media/recordings/<ten_file_User_A>`
  - `POST http://localhost:8080/api/exam/submit` kèm `"userId": <ID_User_A>`
  - `PUT http://localhost:8080/api/auth/profile` kèm `"userId": <ID_User_A>, "fullName": "Bypass Check"` (kiểm tra hồ sơ `User A` không bị sửa)
- **Steps:** Đăng nhập User B ở Postman -> lần lượt gọi 5 request nhắm tới tài nguyên của User A.
- **Expected result:** 4 request đầu đều bị chặn HTTP `403 Forbidden`; `PUT /api/auth/profile` chỉ cập nhật đúng hồ sơ của `User B` theo `HttpSession` (hoàn toàn phớt lờ `userId` giả mạo của User A) và trả `401` nếu chưa đăng nhập.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-05: Chặn truy cập đề thi Private (`isPublic = false`) từ phía học viên
- **Work Package:** WP-6.4 | **Feature:** Private Exam Guard | **Priority:** Critical
- **Preconditions:** Tạo một đề nháp `QA_DRAFT_PRIV` (`isPublic = false`) có sẵn 1 câu hỏi (không công khai). Ghi nhớ `draftExamId`.
- **Test data (Postman / Student):**
  - `GET http://localhost:8080/api/exams/<draftExamId>`
  - `GET http://localhost:8080/api/exam/info/<draftExamId>`
  - `POST http://localhost:8080/api/practice/start` body `{"examId": <draftExamId>}` (kèm `X-CSRF-TOKEN`)
  - Mở URL trình duyệt `/exams/<draftExamId>` ở tab Student.
- **Steps:** Thử mở URL trên UI Student và gọi 3 API trên.
- **Expected result:** Trả HTTP `404 Not Found` (không tìm thấy đề công khai) trên tất cả endpoint học viên; UI báo không tìm thấy/lỗi, không cho xem câu hỏi hay làm bài đề nháp.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-06: Chặn Upload file độc hại, giả mạo Magic Bytes & Path Traversal
- **Work Package:** WP-6.3 / WP-7.2 | **Feature:** Upload Validation & Path Safety | **Priority:** High
- **Preconditions:** Đăng nhập `ADMIN`.
- **Test data:**
  - Tệp `evil.png` chứa nội dung text HTML `<script>alert(1)</script>` upload vào `/api/admin/media/upload`.
  - Tệp `fake.xlsx` chứa text thường upload vào `/api/admin/import-export/validate`.
  - `GET http://localhost:8080/api/media/files/..%2F..%2Fapplication.properties`.
- **Steps:** Thực hiện upload 2 tệp giả trên UI/Postman và thử đường dẫn path traversal.
- **Expected result:** Cả 2 upload bị từ chối HTTP `400` ở kiểm tra magic bytes (không lưu xuống ổ đĩa); đường dẫn chứa `..` bị Spring Web Firewall / `MediaController` chặn HTTP `400/404` và tuyệt đối không đọc tệp ngoài thư mục `uploads/toeic-media/`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-07: Chống CSV Spreadsheet Formula Injection
- **Work Package:** WP-7.3 | **Feature:** CSV Formula Escaping | **Priority:** High
- **Preconditions:** Đăng nhập `ADMIN`. Tạo một câu hỏi test `QA_CSV_SEC` có nội dung `=1+1` và option A là `@SUM(1,2)` (xóa sau khi test).
- **Test data:** `GET http://localhost:8080/api/admin/export/questions?format=csv&search=QA_CSV_SEC`.
- **Steps:**
  1. Tải file CSV xuống máy.
  2. Mở file CSV bằng Notepad/VS Code (kiểm tra ký tự thô) và mở bằng Microsoft Excel.
- **Expected result:** Trong văn bản thô, các ô nguy hiểm được tiền tố hóa bằng dấu nháy đơn (`'=1+1`, `'@SUM(1,2)`); khi mở bằng Excel hiển thị như text thường chứ **không** thực thi thành số `2` hay `3`.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-08: Không lộ Secrets, Passwords, Reset Token trong Response & Log
- **Work Package:** WP-2 / WP-4 / WP-7.3 | **Feature:** Zero Secret Exposure | **Priority:** Critical
- **Preconditions:** Quan sát Network Tab, Console trình duyệt, file Export và Backend Terminal log khi chạy các bước Auth, Users, Export.
- **Test data:** Toàn bộ response của `/api/auth/login`, `/api/auth/me`, `/api/users`, `/api/users/{id}`, `/api/admin/export/analytics`, `/forgot-password`.
- **Steps:** Kiểm tra payload JSON và Backend log ở mỗi thao tác trên.
- **Expected result:** Không thấy chuỗi `password` / hash BCrypt, `resetToken`, `DB_PASSWORD`, `MAIL_PASSWORD`, hay link đặt lại mật khẩu raw in trên log Backend.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-09: Chống SQL Injection ở ô Tìm kiếm
- **Work Package:** WP-2 / WP-6 | **Feature:** Parameterized SQL | **Priority:** High
- **Preconditions:** Đăng nhập Admin và Guest.
- **Test data:** Chuỗi `' OR '1'='1`, `%; DROP TABLE users; --` nhập vào thanh tìm kiếm tại `/`, `/admin/users`, `/admin/questions`, `/admin/exams`.
- **Steps:** Nhập payload trên vào ô search các màn hình liệt kê trên -> quan sát HTTP status & dữ liệu.
- **Expected result:** API trả `200` với kết quả rỗng `[]` (coi toàn bộ chuỗi là literal text trong `PreparedStatement`), không trả về toàn bộ bảng và tuyệt đối không gây HTTP `500` hay lỗi cú pháp SQL.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-SEC-10: Thực thi Postman API Smoke Test Collection (`GoToeic.postman_collection.json`)
- **Work Package:** WP-8.2 | **Feature:** Postman API Smoke Test Runner | **Priority:** High
- **Preconditions:** Import [`docs/api/GoToeic.postman_collection.json`](../api/GoToeic.postman_collection.json) vào Postman Desktop; Backend đang chạy kết nối **duy nhất QA database `toeic_web_qa`** (TUYỆT ĐỐI KHÔNG chạy trên `toeic_web_db`). Điền biến placeholder `studentEmail`, `studentPassword` (`>= 8` ký tự), `adminEmail`, `adminPassword` bằng tài khoản QA cục bộ (không commit secret). Bật Cookie Jar của Postman.
- **Test data:** Bộ **29 request API Smoke Test** (`Folder 0` -> `1` -> `2` -> `3`), tự đồng bộ `{{csrfToken}}`, `{{examId}}`, `{{questionId}}`, `{{submissionId}}`, `{{historyId}}` và dùng `GET /api/history` theo `HttpSession` (không truyền `?userId=`).
- **Steps:**
  1. Xác minh biến `baseUrl = http://localhost:8080` và Backend Terminal đang trỏ `DB_URL=.../toeic_web_qa`.
  2. Nếu chạy lại nhiều lần trên cùng `toeic_web_qa`, đổi `studentEmail` sang email QA mới hoặc chấp nhận `1.1 Register` trả `400` (đã tồn tại) nếu giữ nguyên email cũ.
  3. Chạy Collection Runner theo đúng thứ tự `Folder 0 -> 1 -> 2 -> 3` (Student giữ phiên hết Folder 2 và Logout ở `2.8`, sau đó Admin đăng nhập ở `3.1`).
- **Expected result:** Toàn bộ các assertion Smoke Test (`0.1`–`0.3` CSRF; `1.1`–`1.7` Auth/Profile/Anti-Enumeration; `2.1`–`2.9` Exam/Masking/Practice/Submit Practice + Replay Idempotency/History + Logout; `3.1`–`3.10` Admin Read/Analytics/Template/Export + Logout) đều PASS trên Postman. *(Lưu ý phạm vi: Postman Collection này là Smoke Test 29 request; bài thi 4 kỹ năng Speaking/Writing, thao tác UI CRUD Admin & luồng Upload/Import Excel đầy đủ được kiểm tra qua các test case trình duyệt trong Nhóm B, C, E.)*
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

---

### Nhóm E – UI/UX, CROSS-BROWSER & RESPONSIVE VIEWPORTS

#### TC-UI-01: Tương thích Google Chrome & Microsoft Edge (Desktop `1920x1080` & `1440x900`)
- **Work Package:** WP-8.3 | **Feature:** Cross-Browser Desktop | **Priority:** High
- **Preconditions:** Mở ứng dụng trên cả **Google Chrome** và **Microsoft Edge**.
- **Test data:** Toàn bộ luồng Guest -> Student -> Mock Test 01 -> Admin.
- **Steps:**
  1. Kiểm tra `/` , `/exams/{id}`, `/result`, `/admin`, `/admin/questions`, `/admin/exams`, `/admin/import-export` trên Chrome `1920px` và `1440px`.
  2. Lặp lại trên Microsoft Edge.
- **Expected result:** Cả 2 trình duyệt hiển thị đồng nhất font, màu sắc, bảng, biểu đồ Chart.js, điều khiển audio/video/record micro hoạt động bình thường, Console không báo lỗi JS.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-02: Laptop Viewport (`1366x768`) — Phòng thi & Biểu đồ Admin
- **Work Package:** WP-8.3 | **Feature:** Laptop Layout | **Priority:** High
- **Preconditions:** Đặt DevTools Responsive mode `1366 x 768`.
- **Test data:** Trang phòng thi Reading Part 7, trang `/admin` Analytics, `/admin/exams`.
- **Steps:** Mở các trang trên ở kích thước `1366x768`, kiểm tra scroll ngang toàn trang và độ rõ của nút Nộp bài / Modal.
- **Expected result:** Nội dung vừa khung `1366px`, không có thanh cuộn ngang bất thường của `body`, nút thao tác và biểu đồ không bị cắt mép.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-03: Tablet Viewport (`768x1024`) — Sidebar Drawer & Bảng dữ liệu
- **Work Package:** WP-8.3 | **Feature:** Tablet Responsive | **Priority:** High
- **Preconditions:** Đặt DevTools Responsive mode `768 x 1024` trên Chrome/Edge.
- **Test data:** `/`, `/exams/{id}`, `/admin`, `/admin/questions`, `/admin/users`.
- **Steps:**
  1. Kiểm tra thanh Menu trên đầu trang công khai và nút mở Sidebar Drawer ở trang Admin (`md`/`lg` breakpoint).
  2. Kiểm tra bảng ở `/admin/users` & `/admin/questions` có cuộn ngang bên trong container hay tràn ra ngoài màn hình.
- **Expected result:** Sidebar chuyển thành Drawer đóng/mở được; bảng có `overflow-x-auto` không làm vỡ layout cha; modal hiển thị vừa màn hình.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-04: Mobile Viewport (`390x844` & `375x667`) — Điều hướng, Phòng thi, Audio & S&W
- **Work Package:** WP-8.3 | **Feature:** Mobile Responsive | **Priority:** High
- **Preconditions:** Đặt DevTools Responsive mode `390x844` (iPhone 12/14) và `375x667` (iPhone SE).
- **Test data:** `/`, `/login`, `/exams/{id}` (Listening, Reading Part 7, Speaking, Writing), `/admin/import-export`.
- **Steps:**
  1. Mở menu Hamburger trên Header -> thử di chuyển qua Trang chủ, Luyện tập, Lịch sử, Đăng xuất.
  2. Vào phòng thi Listening/Part 7/Speaking/Writing ở chiều rộng `375px`: kiểm tra thanh phát Audio, nút thu âm, khung nhập bài viết và bảng chọn câu hỏi.
  3. Mở `/admin/import-export` ở `375px`: kiểm tra nút tải template, bảng preview lỗi cuộn ngang.
- **Expected result:** Tất cả văn bản, nút bấm, thanh audio và ô nhập không tràn khỏi khung 375px, thao tác chạm dễ dàng, không chồng chữ.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-05: Loading, EmptyState & ErrorState
- **Work Package:** WP-1 / WP-8.3 | **Feature:** UI Feedback States | **Priority:** Medium
- **Preconditions:** Trình duyệt bật Chrome DevTools -> Network Throttling (`Slow 3G` hoặc `Offline` tạm thời để test ErrorState).
- **Test data:** Tìm kiếm chuỗi không khớp ở `/`, `/admin/users`, `/admin/questions`; tắt tạm kết nối mạng hoặc giả lập lỗi API để kiểm tra ErrorState.
- **Steps:**
  1. Bật `Slow 3G` tải `/admin` hoặc `/history` -> quan sát spinner `LoadingState`.
  2. Tìm chuỗi `"zzzz_khong_ton_tai"` -> quan sát `EmptyState`.
  3. Chuyển Network sang `Offline`, bấm Refresh/Retry -> bật lại Online và bấm nút **Thử lại** trên `ErrorState`.
- **Expected result:** Hiện đúng spinner Loading, hộp thông báo Empty rõ nghĩa (không hiện màn hình trắng), nút **Thử lại** phục hồi tải lại dữ liệu khi có mạng.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-06: Hành vi Modal & Chặn nhấn đúp khi đang xử lý
- **Work Package:** WP-8.3 | **Feature:** Modal & Button States | **Priority:** Medium
- **Preconditions:** Ở `/admin/exams` hoặc `/admin/questions` hoặc phòng thi.
- **Test data:** Thao tác mở/đóng `ConfirmModal` và Modal tạo câu hỏi/đề thi.
- **Steps:**
  1. Mở Modal bất kỳ, bấm `X` hoặc Hủy -> kiểm tra đóng sạch và không gửi request.
  2. Bật `Slow 3G`, bấm Nộp bài hoặc Import Confirm -> kiểm tra nút đổi thành `"Đang xử lý..."` và bị `disabled` tránh nhấn 2 lần.
- **Expected result:** Nút disabled trong suốt quá trình request chạy, modal không bị đơ hay kẹt backdrop.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-07: Trợ năng cơ bản & Điều hướng bàn phím
- **Work Package:** WP-8.3 | **Feature:** Keyboard Navigation & Focus | **Priority:** Low
- **Preconditions:** Mở `/login` và phòng thi.
- **Test data:** Phím `Tab`, `Shift+Tab`, `Enter`, `Space`.
- **Steps:**
  1. Ở `/login`, dùng `Tab` di chuyển qua Email -> Mật khẩu -> Nút con mắt -> Nút Đăng nhập -> bấm `Enter`.
  2. Ở nút đóng Modal, kiểm tra có vòng sáng focus nhìn thấy rõ.
- **Expected result:** Thứ tự Tab hợp lý, `Enter` submit form mượt mà, không bẫy bàn phím.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**

#### TC-UI-08: Tối ưu Code Splitting (`DEF-005`) — Kiểm tra Network Bundle cho Guest
- **Work Package:** WP-8.3 | **Feature:** Route-level Lazy Loading | **Priority:** Medium
- **Preconditions:** Chạy bản production static (`http://localhost:8080/`) trên tab ẩn danh, mở DevTools -> tab Network (bộ lọc JS), tích `Disable cache`.
- **Test data:** Route công khai `/`.
- **Steps:**
  1. Tải trang chủ `/` khi là Guest -> ghi nhận danh sách file `.js` đã tải.
  2. Sau đó đăng nhập Admin và vào `/admin` -> quan sát các chunk `.js` mới được tải bổ sung (chứa `AdminDashboardPage` và `chart.js`).
- **Expected result:** Trang chủ `/` chỉ tải chunk cần thiết của luồng công khai, **chưa tải** mã `AdminDashboardPage` / `Chart.js` / `AdminImportExportPage`; chỉ tải động khi vào phân hệ tương ứng.
- **Actual result:** | **Status:** `NOT RUN` | **Tester name:** | **Execution date:** | **Evidence:** | **Defect ID:**
