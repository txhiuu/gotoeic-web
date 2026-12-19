# WP-F REMEDIATION – SECURE ADMIN INITIALIZATION

**Dự án:** GoToeic – Website ôn luyện & thi thử TOEIC 4 kỹ năng  
**Mục tiêu:** Loại bỏ hoàn toàn tài khoản và mật khẩu mặc định yếu khỏi schema PostgreSQL production và tài liệu triển khai, thay bằng cơ chế khởi tạo `ADMIN` an toàn từ biến môi trường và băm `BCrypt` qua `PasswordEncoder` trước khi đưa website lên Internet.

---

## 1. Kết quả kiểm tra trước khắc phục

1. **Vị trí phát hiện:** Chỉ có [database/schema/gotoeic.sql](../../database/schema/gotoeic.sql) (trước đó tại dòng 509–513) thực hiện `INSERT INTO users` cho hai tài khoản mẫu `ADMIN` và `STUDENT` với mật khẩu plaintext mặc định yếu. Tất cả các tệp seed dưới `database/seed/` (`MockTest01_Full4Skills.sql`, `MockTest01_Split_LR_SW.sql`, `MockTest02_LR_SW.sql`, `MockTest03_LR_SW.sql`, `MockTest04_LR_SW.sql`, `Data_TOEIC_Mau.sql`) đều không chứa `INSERT INTO users`.
2. **Cơ chế đăng nhập & băm mật khẩu:**
   - [UserDAOImpl.java](../../backend/src/main/java/com/nhom5/toeicbackend/dao/UserDAOImpl.java) lưu người dùng mới bằng `passwordEncoder.encode(...)` (`BCrypt`) và xác thực đăng nhập bằng `BCryptPasswordEncoder.matches(...)` khi hash khớp mẫu `$2[aby]$...` (chỉ tự động nâng cấp mật khẩu plaintext cũ sang `BCrypt` cho các bản ghi legacy trong database nếu có trước đây).
   - Hệ thống trước đợt sửa này chưa có bean `PasswordEncoder` dùng chung ở tầng config và chưa có cơ chế bootstrap `ADMIN` qua biến môi trường.
3. **Tài liệu & mẫu cấu hình:** [README.md](../../README.md), [WP_F_PRE_DEPLOY_AUDIT.md](WP_F_PRE_DEPLOY_AUDIT.md), [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md), [RENDER_NEON_DEPLOYMENT.md](RENDER_NEON_DEPLOYMENT.md) và [WP_F_REPORT.md](WP_F_REPORT.md) có nhắc tới thông tin tài khoản mặc định cũ; [.env.production.example](.env.production.example) và [render.yaml](../../render.yaml) chưa khai báo biến `BOOTSTRAP_ADMIN_*`.
4. **Dữ liệu test H2 nội bộ:** [backend/src/test/resources/data.sql](../../backend/src/test/resources/data.sql) chỉ phục vụ chạy H2 test nội bộ của suite JUnit tự động, **không** dùng cho PostgreSQL thật (`toeic_web_db`, `toeic_web_qa` hay Neon).

---

## 2. Thay đổi đã triển khai

### A. Loại bỏ tài khoản mặc định khỏi SQL Production
- Chỉnh sửa [database/schema/gotoeic.sql](../../database/schema/gotoeic.sql): xóa hoàn toàn khối `INSERT INTO users` chứa tài khoản và mật khẩu mặc định; bổ sung chú thích hướng dẫn khởi tạo `ADMIN` qua `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` và đăng ký `STUDENT` tại `/register`. Giữ nguyên toàn bộ 16 bảng, dữ liệu `parts`, `topics`, `levels`, đề khởi tạo và `exams_questions`.

### B. Cơ chế Bootstrap Admin an toàn từ Environment Variables
- Tạo [PasswordEncoderConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/PasswordEncoderConfig.java): cung cấp bean `@Bean public PasswordEncoder passwordEncoder()` (`BCryptPasswordEncoder`) tách độc lập khỏi [WebConfig.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/WebConfig.java) để tránh vòng lặp phụ thuộc với `SessionAuthService`.
- Cập nhật [UserDAOImpl.java](../../backend/src/main/java/com/nhom5/toeicbackend/dao/UserDAOImpl.java): nhận `PasswordEncoder` dùng chung qua `@Autowired(required = false) setPasswordEncoder(PasswordEncoder)` (vẫn giữ `new BCryptPasswordEncoder()` mặc định khi khởi tạo độc lập).
- Tạo [AdminBootstrapInitializer.java](../../backend/src/main/java/com/nhom5/toeicbackend/config/AdminBootstrapInitializer.java) (`@Component implements ApplicationRunner`):
  - Đọc `${app.bootstrap.admin.email:${BOOTSTRAP_ADMIN_EMAIL:}}`, `${app.bootstrap.admin.password:${BOOTSTRAP_ADMIN_PASSWORD:}}` và `${app.bootstrap.admin.full-name:${BOOTSTRAP_ADMIN_NAME:GoToeic Administrator}}`.
  - **Bỏ qua an toàn** (`return false`) nếu thiếu hoặc rỗng một trong hai biến email / password.
  - **Không ghi đè tài khoản đã tồn tại:** kiểm tra `userDAO.getNGUOIDUNG(normalizedEmail).isPresent()`; nếu đã có trong database (kể cả `ADMIN` đã đổi mật khẩu hoặc `STUDENT`), giữ nguyên hoàn toàn mật khẩu, vai trò và trạng thái hoạt động.
  - **Kiểm tra hợp lệ & độ mạnh:** kiểm tra định dạng email và yêu cầu mật khẩu tối thiểu `8` ký tự khác khoảng trắng, kết hợp cả chữ cái và chữ số hoặc ký tự đặc biệt (ném `IllegalStateException` nếu cấu hình sai/yếu).
  - **Băm `BCrypt` & chống lộ log:** tạo tài khoản với `role = "ADMIN"`, `isActive = true` qua `userDAO.save(admin)` (băm `BCrypt` trước khi ghi SQL), xử lý an toàn trường hợp khởi chạy đồng thời (`DataIntegrityViolationException`), tuyệt đối không ghi email, mật khẩu gốc hay `BCrypt` hash vào log.
- Cập nhật [application-prod.properties](../../backend/src/main/resources/application-prod.properties) và [application.properties.example](../../backend/src/main/resources/application.properties.example) để khai báo binding `app.bootstrap.admin.*`.

### C. Tài liệu & mẫu cấu hình Deployment
- Cập nhật [.env.production.example](.env.production.example) và [render.yaml](../../render.yaml) với các biến `BOOTSTRAP_ADMIN_NAME`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` dưới dạng placeholder / `sync: false` (không chứa giá trị bí mật).
- Làm sạch toàn bộ tham chiếu mật khẩu mặc định cũ và cập nhật quy trình khởi tạo Admin an toàn trong:
  - [README.md](../../README.md) (Mục 8)
  - [WP_F_PRE_DEPLOY_AUDIT.md](WP_F_PRE_DEPLOY_AUDIT.md)
  - [DATABASE_MIGRATION_GUIDE.md](DATABASE_MIGRATION_GUIDE.md)
  - [RENDER_NEON_DEPLOYMENT.md](RENDER_NEON_DEPLOYMENT.md)
  - [WP_F_REPORT.md](WP_F_REPORT.md)

---

## 3. Kiểm thử tự động & Xác minh Regression

### Unit & Integration Tests mới ([WpFAdminBootstrapTest.java](../../backend/src/test/java/com/nhom5/toeicbackend/WpFAdminBootstrapTest.java))
- **`ADM-BOOT-01`:** Xác minh bootstrap tự động tạo tài khoản `ADMIN` trên H2 isolated DB, mật khẩu lưu dạng `BCrypt` hợp lệ (`$2[aby]$...`), khớp `passwordEncoder.matches(...)`, kiểm tra `OutputCaptureExtension` không có plaintext password hay `BCrypt` hash trong log, đăng nhập thành công và gọi `GET /api/admin/exams` trả `200`, đồng thời kiểm chứng chạy lại bootstrap với mật khẩu khác **không ghi đè** mật khẩu của Admin đã tồn tại.
- **`ADM-BOOT-02`:** Xác minh bỏ qua khi thiếu `BOOTSTRAP_ADMIN_EMAIL` hoặc `BOOTSTRAP_ADMIN_PASSWORD`, từ chối email sai định dạng / mật khẩu yếu ngắn hoặc chỉ gồm chữ số (`IllegalStateException`), và không chiếm quyền/nâng quyền tài khoản `STUDENT` đã tồn tại.
- **`ADM-BOOT-03`:** Kiểm tra tĩnh [database/schema/gotoeic.sql](../../database/schema/gotoeic.sql) xác nhận không chứa `INSERT INTO users`, không chứa tài khoản `ADMIN` mẫu hay chuỗi mật khẩu mặc định cũ.

### Kết quả chạy toàn bộ Backend Suite sau chỉnh sửa cuối cùng
Lệnh thực thi trong `backend/`:
```powershell
.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"
```
- **Tổng kết:** **`Tests run: 139, Failures: 0, Errors: 0, Skipped: 0`** (`BUILD SUCCESS` trong `53.569 s`).
- Chi tiết các nhóm liên quan chính:
  - `WpFAdminBootstrapTest`: `3/3` (`1.636 s`)
  - `WpFProductionReadinessTest`: `5/5` (`0.628 s`)
  - `AdminCrudTest`: `3/3`, `DangNhapTest`: `3/3`, `LoginTest`: `2/2`, `Wp2SecurityAndExamTest`: `9/9`, `Wp3DatabaseAndDatasetTest`: `6/6`, `Wp4AccountProfileTest`: `6/6`, `Wp4aCsrfSecurityTest`: `6/6`, `Wp4bSmtpIntegrationTest`: `5/5`, `Wp61AdminDashboardAuthTest`: `5/5`, `Wp62UserManagementTest`: `5/5`, `Wp63QuestionBankManagementTest`: `4/4`, `Wp64ExamManagementTest`: `3/3`, `WpCSessionAndIdorTest`: `5/5` và toàn bộ các suite hồi quy khác đều đạt `0` lỗi, `0` skipped.

---

## 4. Ràng buộc an toàn đã tuân thủ

- Không đụng chạm `toeic_web_db` hoặc `toeic_web_qa`.
- Không ghi mật khẩu thật, API key, token hay chuỗi hash vào mã nguồn, SQL, README hoặc tài liệu deployment.
- Không chạy `git add`, `git commit`, `git push` hoặc thay đổi nhánh Git.
- Không ghi đè file `application.properties` cục bộ của máy dev.
