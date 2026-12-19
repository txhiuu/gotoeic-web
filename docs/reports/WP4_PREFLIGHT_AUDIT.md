# WP-4 PREFLIGHT AUDIT & IMPLEMENTATION PLAN – ACCOUNT & PROFILE

> **Ngày lập:** 09/12/2026  
> **Trạng thái Work Package:** `WP-1: DONE` · `WP-2: DONE` · `WP-3: DONE` (`34/34 WP3_CHECK PASS`) · **`WP-4: IN PROGRESS` (đã hoàn tất CSRF Synchronizer Token WP-4A & tích hợp SMTP `JavaMailSender` WP-4B với `70/70` JUnit PASS; chờ kiểm thử gửi email SMTP thực tế trên Windows 11 trước khi đóng — chưa bắt đầu WP-5)**  
> **Phạm vi đối chiếu:** `backend/src/main/java/...`, `frontend/src/...`, `gotoeic.sql`, `schema.sql`, `BaoCao_HoanThien_Nhom05.docx` (`UC-01`, `UC-04`, `UC-05`, `UC-13`, `UC-14`, `UC-15`), `PROJECT_COMPLETION_ROADMAP.md`, `REQUIREMENT_TRACEABILITY.md`.

---

## 1. Chức năng đã hoàn thành (kế thừa từ WP-1 / WP-2 / WP-3)

### Backend
- **Đăng nhập & Phiên (`UC-01`):**
  - `POST /api/auth/login` ([AuthController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/AuthController.java)) và alias `/api/dangnhap/kiemTraDangNhap`, `/api/dang-nhap/kiemTraDangNhap` ([DangNhapController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/DangNhapController.java)).
  - Chống session fixation qua `AuthSessionHelper.bindAuthenticatedSession()` (gọi `HttpServletRequest.changeSessionId()` khi session đã tồn tại).
  - Băm mật khẩu BCrypt và tự động nâng cấp mật khẩu plaintext cũ khi đăng nhập hợp lệ (`UserDAOImpl.checkLogin()`).
  - Kiểm tra khóa quản trị `user.getIsActive()` trước khi cấp session; khóa tạm brute-force 5 phút (HTTP `429`) sau 3 lần sai qua bảng `login_attempts` với `SELECT ... FOR UPDATE` (`LoginAttemptServiceImpl`, `LoginAttemptDAOImpl`).
- **Kiểm tra phiên & Đăng xuất (`GET /api/auth/me`, `POST /api/auth/logout`):**
  - `GET /api/auth/me` truy vấn lại `userDAO.findById(userId)`, hủy session và trả `401` nếu tài khoản không còn tồn tại hoặc bị khóa (`!isActive`).
  - `POST /api/auth/logout` hủy `HttpSession` và gửi `Set-Cookie: JSESSIONID=; Max-Age=0; HttpOnly; SameSite=Lax`.
- **Đăng ký cơ bản (`POST /api/auth/register`, `/api/dangnhap/dangKy`):** kiểm tra email duy nhất (lowercase/trimmed), họ tên `>= 2` ký tự, băm BCrypt, gán vai trò `STUDENT`.
- **Bảo vệ serialization & Schema nền:** `User.java` đã gắn `@JsonIgnore` lên `password`, `resetToken`, `resetTokenExpiresAt`; bảng `users` trong `gotoeic.sql` & `schema.sql` đã có sẵn cột `reset_token` và `reset_token_expires_at`.

### React Frontend
- `AuthContext.jsx`: tự khôi phục trạng thái đăng nhập bằng `GET /api/auth/me` khi mở app (không mất phiên sau F5); cung cấp `login`, `registerAndLogin`, `logout`, `refreshSession`.
- `ProtectedRoute.jsx`: chặn Guest truy cập `/profile`, `/history`, `/progress` và yêu cầu `role === 'ADMIN'` cho `/admin/**`.
- `AuthPage.jsx`: giao diện Đăng nhập / Đăng ký hoàn chỉnh kèm Toast/inline error; route `/forgot-password` hiện hiển thị `PendingApiBanner` trung thực (chưa giả lập).
- `ProfilePage.jsx`: hiển thị `fullName`, `email`, `role` từ `AuthContext` kèm `PendingApiBanner` (không giả lập thao tác lưu).
- `PublicLayout.jsx` & `AdminLayout.jsx`: menu tài khoản & nút Đăng xuất gọi `POST /api/auth/logout`; đã có sẵn component tái sử dụng `ConfirmModal.jsx`.

---

## 2. Phân loại hiện trạng các hạng mục WP-4 & danh sách còn thiếu

| Chức năng / Hạng mục | Nguồn yêu cầu | Phân loại hiện trạng | Chi tiết thiếu sót / sai lệch thực tế |
|---|---|---|---|
| Đăng ký đủ chuẩn độ dài mật khẩu (`>= 8` ký tự) | `UC 3.2.4`, Roadmap WP-4 | **Có triển khai nhưng còn lỗi / lệch chuẩn** | `DangNhapServiceImpl.dangKy()` (`line 127`) và `AuthPage.jsx` (`line 90`) đang validate `>= 6` ký tự thay vì `>= 8` ký tự; thông báo trùng email gộp chung `"Email đã tồn tại hoặc có lỗi xảy ra!"` thay vì `"Email đã được sử dụng"`; `ToeicBackendApplicationTests.testRegisterApi()` đang test với `"123456"` |
| Xem hồ sơ đầy đủ (gồm `createdAt`) & Cập nhật họ tên (`UC-13`) | `UC 3.2.13`, Roadmap WP-4 | **Giao diện chỉ xem tối giản / Chưa có API** | Thiếu `GET /api/auth/profile` & `PUT /api/auth/profile`; `GET /api/auth/me` chưa trả `createdAt`; `UserDAO` chưa có `updateProfile(id, fullName)`; `ProfilePage.jsx` chưa có form sửa tên, nút Hủy & đồng bộ `AuthContext` |
| Đổi mật khẩu (`UC-14`) | `UC 3.2.14`, Roadmap WP-4 | **Chưa triển khai (UI có banner chờ BE)** | Thiếu `POST /api/auth/change-password`, thiếu xác thực `currentPassword` (BCrypt), kiểm tra mật khẩu mới `>= 8` ký tự, cấm trùng mật khẩu cũ, kiểm tra `confirmPassword`, thiếu form trên `ProfilePage.jsx` |
| Quên & Đặt lại mật khẩu token 15 phút (`UC-05`) | `UC 3.2.5`, Roadmap WP-4 | **Chưa triển khai (chỉ có cột DB & `PendingApiBanner`)** | Thiếu `POST /api/auth/forgot-password`, `GET /api/auth/reset-password/validate`, `POST /api/auth/reset-password`; thiếu dịch vụ gửi email (hoặc chế độ demo có kiểm soát); thiếu `ResetPasswordPage.jsx`, form nhập email ở `/forgot-password`, route `/reset-password` ở `App.jsx` & `WebConfig.java` |
| Hộp thoại xác nhận Đăng xuất (`UC-15`) | `UC 3.2.15`, Roadmap WP-4 | **Có triển khai nhưng thiếu bước xác nhận** | `PublicLayout.jsx` (`line 40`) & `AdminLayout.jsx` (`line 86`) gọi `logout()` ngay khi click, chưa mở `ConfirmModal` hỏi `"Bạn có chắc chắn muốn đăng xuất?"` |
| Xử lý hết hạn phiên (HTTP `401`) trên React Client | Roadmap WP-4 | **Chưa triển khai đồng bộ** | `apiRequest()` ném `ApiError(401)` nhưng chưa thông báo cho `AuthContext` tự xóa `currentUser` và báo phiên hết hạn khi cookie mất hiệu lực giữa phiên |

---

## 3. Backend cần chỉnh sửa hoặc bổ sung

1. **`UserDAO.java` & `UserDAOImpl.java`** (tái sử dụng `JdbcTemplate` & `BCryptPasswordEncoder` hiện có):
   - Thêm `int updateProfile(int id, String fullName)` — **không dùng** `update(User)` sẵn có (vì `update(User)` ghi cả `role` và `is_active`, dễ gây rủi ro leo thang đặc quyền nếu gọi nhầm).
   - Thêm `int updatePassword(int id, String encodedPassword)`.
   - Thêm `int saveResetToken(int id, String resetTokenHash, Timestamp expiresAt)`.
   - Thêm `Optional<User> findByResetTokenHash(String resetTokenHash)` (chỉ đọc `id, email, full_name, role, is_active, created_at, reset_token, reset_token_expires_at`).
   - Thêm `boolean consumeResetTokenAndUpdatePassword(String resetTokenHash, String encodedPassword, Timestamp now)` thực thi câu `UPDATE users SET password = ?, reset_token = NULL, reset_token_expires_at = NULL WHERE reset_token = ? AND reset_token_expires_at IS NOT NULL AND reset_token_expires_at > ? AND is_active = TRUE` để **đảm bảo sử dụng 1 lần ở mức atomic CSDL**.
2. **`DangNhapService.java` & `DangNhapServiceImpl.java`** (tái sử dụng `Clock`, `UserDAO`, `LoginAttemptService`):
   - Cập nhật `dangKy()`: validate mật khẩu `>= 8` ký tự; tách kiểm tra trùng email rõ ràng trước/sau `registerUser` để trả thông báo `"Email đã được sử dụng"`. (Lưu ý: `kiemTraDangNhap` giữ nguyên nhận mọi mật khẩu không rỗng để không khóa nhầm tài khoản seed `123456` nếu người dùng cũ chưa đổi mật khẩu).
   - Bổ sung `getProfile(int userId)` và `updateProfile(int userId, String fullName)` (validate `fullName` không rỗng, độ dài hợp lệ `2..255`, không cho sửa `email`, kiểm tra `isActive`).
   - Bổ sung `changePassword(int userId, String currentPassword, String newPassword, String confirmPassword)` (xác thực `currentPassword` bằng `userDAO.checkLogin`, kiểm tra `newPassword >= 8` ký tự, khác `currentPassword`, khớp `confirmPassword`, lưu BCrypt).
   - Bổ sung `requestPasswordReset(String email, String appBaseUrl)`, `validateResetToken(String rawToken)`, `resetPassword(String rawToken, String newPassword, String confirmPassword)` (sinh 32-byte `SecureRandom` Base64URL token, lưu SHA-256 hex `resetTokenHash`, hết hạn `+15` phút theo `Clock`).
3. **Dịch vụ Email tùy chọn & cấu hình (`backend/pom.xml`, `MailNotificationService` hoặc helper trong `service/`):**
   - Cân nhắc thêm `spring-boot-starter-mail` + `@Autowired(required = false) JavaMailSender` để gửi email thật khi `app.auth.mail-enabled=true` & có cấu hình `SPRING_MAIL_*` trong `.env`. Nếu chưa bật SMTP (môi trường demo local), log rõ cảnh báo server và chỉ trả demo link khi bật cờ `app.auth.dev-expose-reset-link=true` (mặc định `false`).
4. **`AuthController.java`:**
   - Bổ sung:
     - `GET /api/auth/profile`
     - `PUT /api/auth/profile`
     - `POST /api/auth/change-password` (gọi `httpRequest.changeSessionId()` sau khi đổi mật khẩu thành công)
     - `POST /api/auth/forgot-password`
     - `GET /api/auth/reset-password/validate`
     - `POST /api/auth/reset-password`
   - Bổ sung `createdAt` vào payload của `GET /api/auth/me` (không phá tương thích ngược).
   - Mọi endpoint `/profile` và `/change-password` phải kiểm tra `HttpSession` + `userDAO.findById(userId)` + `isActive`, trả `401` nếu chưa đăng nhập hoặc tài khoản vừa bị khóa.
5. **`WebConfig.java`:**
   - Bổ sung `"/reset-password"` vào `addViewControllers()` để F5 trực tiếp link từ email không bị 404.
6. **`ToeicBackendApplicationTests.java`:**
   - Cập nhật mật khẩu trong `testRegisterApi()` (`"123456"` -> `"MatKhau123"`) phù hợp chuẩn mới `>= 8` ký tự.

---

## 4. Frontend React cần chỉnh sửa hoặc bổ sung

1. **`frontend/src/api/client.js` & `frontend/src/contexts/AuthContext.jsx`:**
   - Hỗ trợ callback `onUnauthorized` (khi API protected khác `/api/auth/login` trả `401` lúc đang có `currentUser`) để xóa state phiên cục bộ và bật thông báo `"Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại"`.
   - Thêm hàm `updateLocalUser(partialUser)` hoặc gọi `refreshSession()` sau khi cập nhật tên ở `ProfilePage`.
2. **`frontend/src/api/index.js`:**
   - Bổ sung vào `authApi`: `getProfile()`, `updateProfile({ fullName })`, `changePassword({ currentPassword, newPassword, confirmPassword })`, `forgotPassword({ email })`, `validateResetToken(token)`, `resetPassword({ token, newPassword, confirmPassword })`.
3. **`frontend/src/pages/AuthPage.jsx`:**
   - Cập nhật validation Đăng ký lên tối thiểu `8` ký tự (kèm placeholder/thông báo `"Mật khẩu tối thiểu 8 ký tự"`).
   - Thay `PendingApiBanner` ở `mode === 'forgot'` bằng form Quên mật khẩu gọi `authApi.forgotPassword({ email })`, có trạng thái loading/error/success (và chỉ hiển thị liên kết thử nghiệm khi Backend ở dev mode thực sự trả trường demo).
4. **`frontend/src/pages/ResetPasswordPage.jsx` & `frontend/src/App.jsx`:**
   - Tạo trang đặt lại mật khẩu cho route `/reset-password` đọc query `?token=...`, tự kiểm tra hiệu lực token bằng `validateResetToken` lúc tải trang (`LoadingState`, `ErrorState` nếu hết hạn/không hợp lệ), form nhập mật khẩu mới (`>= 8`) + xác nhận -> gọi `resetPassword` -> điều hướng về `/login`.
5. **`frontend/src/pages/ProfilePage.jsx`:**
   - Gỡ `PendingApiBanner`; gọi `authApi.getProfile()` để hiển thị `fullName`, `email` (chỉ đọc), `role`, `createdAt` (format ngày tiếng Việt).
   - Tích hợp 2 khối thao tác thực tế: (1) Sửa họ và tên + nút Hủy khôi phục giá trị cũ; (2) Đổi mật khẩu (`currentPassword`, `newPassword >= 8`, `confirmPassword`) có hiện/ẩn mật khẩu & validation đầy đủ.
6. **`frontend/src/components/layouts/PublicLayout.jsx` & `AdminLayout.jsx`:**
   - Dùng `ConfirmModal` sẵn có khi bấm nút Đăng xuất (`"Bạn có chắc chắn muốn đăng xuất?"` -> `"Đồng ý"` / `"Hủy"` theo đúng `UC-15`).

---

## 5. Đánh giá Cơ sở dữ liệu (`gotoeic.sql` & `schema.sql`)

- **Kết luận:** **Không cần thay đổi cấu trúc bảng (`ALTER TABLE` / migration) trong WP-4.**
- **Lý do đã xác minh thực tế:** Bảng `users` trong cả [gotoeic.sql](../../database/schema/gotoeic.sql#L4-L18) (PostgreSQL 18) và [schema.sql](../../backend/src/test/resources/schema.sql#L12-L22) (H2) đã có đủ toàn bộ cột cần thiết từ WP-3:
  - `id`, `email`, `password` (`VARCHAR(255)` đủ lưu BCrypt 60 ký tự)
  - `full_name`, `role`, `is_active`, `created_at`
  - `reset_token VARCHAR(255)` (đủ lưu SHA-256 hex 64 ký tự)
  - `reset_token_expires_at TIMESTAMP NULL`
- *Ghi chú tối ưu không bắt buộc:* Ở quy mô BTL hiện tại (~vài chục/vài trăm user), truy vấn `WHERE reset_token = ?` chưa bắt buộc tạo index mới; nếu muốn tối ưu thêm ở WP-8 có thể thêm `CREATE INDEX IF NOT EXISTS idx_users_reset_token ON users(reset_token) WHERE reset_token IS NOT NULL;` dưới dạng additive thuần túy.

---

## 6. API Contract dự kiến cho WP-4

| Endpoint | Quyền | Request JSON | Response thành công (`200`) | Lỗi chuẩn |
|---|---|---|---|---|
| `GET /api/auth/profile` | Đã đăng nhập (`STUDENT`/`ADMIN`) | — | `{ success: true, user: { id, email, fullName, role, isActive, createdAt } }` | `401` (chưa đăng nhập / phiên hết hạn / tài khoản bị khóa) |
| `PUT /api/auth/profile` | Đã đăng nhập | `{ "fullName": "Nguyen Van B" }` (`email` nếu gửi kèm sẽ bị bỏ qua) | `{ success: true, message: "Cập nhật thành công", user: { id, email, fullName, role, isActive, createdAt } }` | `400` (`Họ tên không được để trống` / định dạng), `401` |
| `POST /api/auth/change-password` | Đã đăng nhập | `{ "currentPassword": "...", "newPassword": "...", "confirmPassword": "..." }` | `{ success: true, message: "Đổi mật khẩu thành công" }` | `400` (`newPassword < 8`, trùng MK cũ, xác nhận không khớp, sai `currentPassword`), `401` |
| `POST /api/auth/forgot-password` | Công khai | `{ "email": "user@gmail.com" }` | `{ success: true, message: "..." }` *(tùy chọn trả `demoResetUrl` **chỉ khi** bật cờ dev không dùng SMTP)* | `400` (email trống/sai định dạng/không tồn tại nếu theo UC hoặc tài khoản bị khóa), `429` (nếu vượt cooldown gửi liên tiếp) |
| `GET /api/auth/reset-password/validate?token=...` | Công khai | Query `token` | `{ valid: true, message: "Liên kết hợp lệ" }` | `400` (`Đường link không hợp lệ hoặc đã hết hạn`) |
| `POST /api/auth/reset-password` | Công khai | `{ "token": "...", "newPassword": "...", "confirmPassword": "..." }` | `{ success: true, message: "Đặt lại mật khẩu thành công" }` | `400` (token sai/hết hạn/đã dùng, MK mới `< 8`, xác nhận không khớp) |

*(Ghi chú: không trả `password`, `resetToken`, `resetTokenExpiresAt` trong bất kỳ API response nào; đối tượng `User` đã có `@JsonIgnore` và endpoint profile trả DTO/Map sạch.)*

---

## 7. Các trường hợp kiểm thử cần có (`Wp4AccountProfileTest` + Regression + Vite Build)

1. **Register 8-char rule:** Đăng ký mật khẩu `< 8` ký tự trả `400`; `>= 8` ký tự trả `200`, BCrypt lưu DB; email trùng trả `400` đúng thông báo.
2. **Profile (`GET`/`PUT /api/auth/profile`):**
   - Guest gọi `GET`/`PUT` bị `401`.
   - Student sửa `fullName` -> `200`, DB cập nhật, `GET /api/auth/me` trả tên mới.
   - Gửi kèm `"email": "hack@gmail.com"` trong `PUT /api/auth/profile` -> email trong DB **không bị thay đổi**.
   - `fullName` rỗng -> `400`.
   - Tài khoản bị Admin khóa (`is_active = false`) giữa phiên -> bị hủy session và trả `401`.
3. **Change Password (`POST /api/auth/change-password`):**
   - Guest bị `401`.
   - Sai `currentPassword` -> lỗi (`400`), mật khẩu trong DB không đổi.
   - `newPassword < 8` ký tự / `newPassword` trùng `currentPassword` / `confirmPassword` sai -> `400`.
   - Đổi thành công -> `200`, session ID được xoay (`changeSessionId()`), đăng nhập bằng MK cũ thất bại (`401`), đăng nhập bằng MK mới thành công (`200`), DB lưu BCrypt hash mới.
4. **Forgot & Reset Password (`UC-05`):**
   - `forgot-password` tạo token hash SHA-256 khác raw token trong `users.reset_token`, `reset_token_expires_at = now + 15 phút`.
   - Tài khoản bị khóa (`is_active = false`) không thể dùng forgot/reset để mở khóa.
   - `validateResetToken` với token hợp lệ trả `valid: true`, token sai hoặc quá 15 phút (`Clock` kiểm soát) trả `400`.
   - `resetPassword` thành công: đổi mật khẩu mới (BCrypt), xóa `reset_token = NULL` & `reset_token_expires_at = NULL`, đăng nhập được bằng MK mới.
   - Dùng lại token lần thứ 2 -> thất bại (`400`); gửi yêu cầu forgot mới làm token cũ hết hiệu lực.
   - Kiểm tra JSON trả về của tất cả API auth không chứa `password`, `resetToken`, `resetTokenExpiresAt`.
5. **SPA Routing & Build:** `SpaRoutingTest` pass thêm `/reset-password`; toàn bộ JUnit suite (kế thừa 53 tests WP-1..3 + test WP-4 mới) PASS; `npm run build` PASS.

---

## 8. Rủi ro kỹ thuật, bảo mật & 2 điểm cần người dùng quyết định

1. **[CẦN QUYẾT ĐỊNH #1 – UC 3.2.5 vs Chống User Enumeration]:**  
   - Tài liệu `BaoCao_HoanThien_Nhom05.docx` (`UC 3.2.5`) ghi khi nhập email không tồn tại phải báo `"Email không tồn tại trong hệ thống"`, trong khi chuẩn bảo mật OWASP khuyến nghị trả thông báo trung tính `"Nếu email đã đăng ký, hệ thống đã gửi hướng dẫn đặt lại mật khẩu"` để tránh kẻ tấn công dò danh sách email.  
   - *Đề xuất:* Chọn thông báo trung tính OWASP (hoặc giữ theo UC 3.2.5 nếu bắt buộc chấm đúng kịch bản báo cáo Word — **cần xác nhận của bạn**).
2. **[WP-4B – Đã tích hợp `spring-boot-starter-mail` & `JavaMailSender`]:**  
   - Đã thêm `spring-boot-starter-mail` (`4.1.2`) vào `backend/pom.xml` và hoàn thiện `PasswordResetDeliveryService` với biến môi trường `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS_ENABLE`, `APP_MAIL_ENABLED` (mặc định `false`). `app.auth.dev-expose-reset-link` mặc định `false`, chỉ cho phép ở profile local/dev và tự tắt khi bật SMTP/production; **chờ bạn cấu hình biến môi trường SMTP thật trên Windows 11 để kiểm thử end-to-end ngoài hộp cát trước khi đóng WP-4**.
3. **Tương thích mật khẩu tài khoản seed `123456`:** Chỉ siết tối thiểu `8` ký tự ở **Đăng ký, Đổi mật khẩu, Đặt lại mật khẩu**; không siết `>= 8` ở **Đăng nhập** để `admin@gmail.com` / `student@gmail.com` (`123456`) vẫn đăng nhập bình thường (và `ToeicBackendApplicationTests.testRegisterApi()` cần đổi chuỗi test từ `"123456"` sang `>= 8` ký tự).
4. **Rủi ro từ WP-2 (ghi nhận, không viết lại kiến trúc WP-2):**
   - **CSRF trên Cookie Session (Đã xử lý ở WP-4A):** Hệ thống đã bổ sung cơ chế CSRF Synchronizer Token tương thích `HttpSession` (`GET /api/auth/csrf`, `AuthSessionHelper` với `SecureRandom` + `MessageDigest.isEqual`, `CsrfInterceptor` chạy qua Servlet Filter trước `DispatcherServlet` cho mọi `POST/PUT/PATCH/DELETE` thuộc `/api/**`, xoay token sau Login/Logout/Change Password, CORS `X-CSRF-TOKEN` và React `client.js` lưu token thuần bộ nhớ). Chỉ còn thiếu tích hợp SMTP thực tế (`spring-boot-starter-mail`) nên WP-4 tiếp tục giữ `IN PROGRESS`.
   - **Đổi mật khẩu không hủy session ở trình duyệt khác:** Do dùng `HttpSession` bộ nhớ Servlet container (không thêm Redis/Spring Session theo nguyên tắc giữ nguyên kiến trúc), đổi/reset mật khẩu xoay session hiện tại nhưng phiên cũ trên thiết bị khác chỉ hết hiệu lực khi timeout (`120m`).
5. **Rate limiting & Chống dùng trùng token:** Bổ sung cooldown gửi yêu cầu `forgot-password` (ví dụ 60 giây/email dựa trên `reset_token_expires_at`), lưu hash SHA-256 thay cho raw token, và xóa `reset_token` atomic trong SQL `UPDATE`.

---

## 9. Thứ tự triển khai tối ưu khi được phê duyệt WP-4

1. Xác nhận 2 quyết định (#1 thông báo `forgot-password`, #2 cơ chế SMTP / dev demo reset link).
2. Cập nhật `UserDAO` / `UserDAOImpl` (các hàm profile, password, atomic reset token hash).
3. Cập nhật `DangNhapService*`, `AuthController`, `WebConfig` (`/reset-password`), tùy chọn SMTP (`pom.xml`, `.env.example`, `application.properties.example`).
4. Cập nhật `ToeicBackendApplicationTests` & viết `Wp4AccountProfileTest`, chạy `mvnw.cmd test`.
5. Cập nhật `frontend/src/api/*`, `AuthContext.jsx` (401 handling), `AuthPage.jsx`, `ResetPasswordPage.jsx`, `App.jsx`, `ProfilePage.jsx`, `PublicLayout.jsx` / `AdminLayout.jsx` (`ConfirmModal` logout).
6. Chạy `npm run build` + full `mvnw.cmd test` + nghiệm thu thực tế trên trình duyệt & PostgreSQL 18.

---

## 10. Tiêu chí nghiệm thu WP-4

- Student & Admin xem được hồ sơ (`fullName`, `email`, `role`, `createdAt`), sửa `fullName` lưu thật vào PostgreSQL, F5 giữ nguyên, **không sửa được `email`**.
- Đổi mật khẩu xác thực đúng mật khẩu hiện tại bằng BCrypt, bắt buộc mật khẩu mới `>= 8` ký tự và khác mật khẩu cũ; đăng nhập lại bằng mật khẩu cũ bị từ chối.
- Đăng ký mới bắt buộc mật khẩu `>= 8` ký tự trên cả React FE và Spring Boot BE.
- Quên & Đặt lại mật khẩu sinh token ngẫu nhiên (lưu SHA-256 trong `users.reset_token`), hết hạn đúng 15 phút, **chỉ dùng được 1 lần**, không lộ hash/token nhạy cảm trong response thông thường.
- Đăng xuất có hộp thoại xác nhận (`UC-15`) trên cả `PublicLayout` và `AdminLayout`.
- Tài khoản `is_active = false` không thể xem/sửa hồ sơ, đổi mật khẩu hay đặt lại mật khẩu.
- `npm run build` và toàn bộ bộ test JUnit PASS `100%`, giữ nguyên kiến trúc `Java 21 + Spring Boot + JdbcTemplate + HttpSession + PostgreSQL 18 + ReactJS + Vite + Tailwind CSS`.
