# NEON POSTGRESQL SETUP & MIGRATION GUIDE (WP-F)

> **Quy tắc bắt buộc:** Không sử dụng `toeic_web_db` (Dev) hay `toeic_web_qa` (QA) làm production database. Không copy toàn bộ bảng `users` / lịch sử thi cá nhân từ máy dev lên Neon nếu chưa làm sạch và đổi mật khẩu.

---

## 1. Tạo Project & Database mới trên Neon

1. Truy cập **Neon Console** → **New Project**:
   - Name: `gotoeic-prod`
   - Postgres version: **17** hoặc **18** (tương thích hoàn toàn với `gotoeic.sql`).
   - Cloud & Region: chọn **AWS Asia Pacific (Singapore) (`ap-southeast-1`)** để khớp Render Singapore, giảm độ trễ.
2. Tạo riêng database production (ví dụ `gotoeic_prod` nếu không dùng mặc định `neondb`), và tạo hoặc dùng role sở hữu schema đó.
3. Trong bảng điều khiển **Connection Details**:
   - Chọn **Connection pooling: ON** (lấy host dạng `ep-...-pooler.ap-southeast-1.aws.neon.tech`).
   - Lấy **direct connection URL** (không `-pooler`) chỉ để chạy script `psql` DDL/seed ban đầu từ PowerShell; **khi cấu hình Render dùng URL pooled**:
     `DB_URL=jdbc:postgresql://<POOLER_HOST>/<DB_NAME>?sslmode=require`

---

## 2. Thứ tự khởi tạo Schema & Seed sạch trên Neon (Windows PowerShell)

Thiết lập biến môi trường tạm trong phiên PowerShell hiện tại (nhập mật khẩu an toàn bằng `SecureString`, không lưu ra file):

```powershell
$sec = Read-Host -AsSecureString "Nhap mat khau Neon Direct Connection"
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
try { $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
$env:PGCLIENTENCODING = "UTF8"
$NeonDirectUrl = "postgresql://<NEON_ROLE>@<DIRECT_HOST>/<DB_NAME>?sslmode=require"
```

Chạy tuần tự Schema 16 bảng và bộ đề chuẩn (mọi script đều có `ON CONFLICT` / `WHERE NOT EXISTS` và `ON_ERROR_STOP=1`):

```powershell
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\schema\gotoeic.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\Data_TOEIC_Mau.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\MockTest01_Full4Skills.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\MockTest01_Split_LR_SW.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\MockTest02_LR_SW.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\MockTest03_LR.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\MockTest03_SW.sql
psql "$NeonDirectUrl" -v ON_ERROR_STOP=1 --single-transaction -f .\database\seed\MockTest04_LR_SW.sql
```

---

## 3. Khởi tạo tài khoản Admin an toàn & Công khai đề Demo (BẮT BUỘC SAU SEED)

`database/schema/gotoeic.sql` **không seed sẵn tài khoản hay mật khẩu mặc định** để tránh lộ thông tin đăng nhập yếu khi triển khai Internet. Hãy khởi tạo tài khoản quản trị một cách an toàn theo các bước sau:

1. Trên Render Dashboard (**Environment**) hoặc phiên chạy cục bộ, khai báo cặp biến môi trường:
   - `BOOTSTRAP_ADMIN_EMAIL` (ví dụ email quản trị viên thực tế của bạn)
   - `BOOTSTRAP_ADMIN_PASSWORD` (mật khẩu mạnh tối thiểu 8 ký tự, khuyến nghị 12+ ký tự gồm chữ hoa, chữ thường, số và ký tự đặc biệt; tuyệt đối không dùng mật khẩu dễ đoán hoặc chuỗi số đơn giản)
   - *(Tùy chọn)* `BOOTSTRAP_ADMIN_NAME` (mặc định: `GoToeic Administrator`)
2. Khi Backend khởi chạy qua `AdminBootstrapInitializer`:
   - Nếu thiếu một trong hai biến `BOOTSTRAP_ADMIN_EMAIL` hoặc `BOOTSTRAP_ADMIN_PASSWORD`, hệ thống bỏ qua an toàn và không tạo tài khoản.
   - Nếu email đã tồn tại trong bảng `users`, hệ thống **không ghi đè** mật khẩu, vai trò hoặc trạng thái khóa hiện hữu.
   - Nếu email chưa tồn tại và mật khẩu đạt chuẩn độ mạnh, hệ thống dùng `PasswordEncoder` (`BCrypt`) để băm mật khẩu trước khi lưu với vai trò `ADMIN` (không ghi mật khẩu hay hash vào log).
3. Đối với tài khoản **Học viên (`STUDENT`)**, đăng ký trực tiếp qua giao diện `/register` (`POST /api/auth/register`) bằng mật khẩu riêng đạt chuẩn bảo mật; nếu có tài khoản thử nghiệm cũ trong database đã tạo trước đó, hãy đổi mật khẩu ngay tại `/profile` (`POST /api/auth/change-password`) hoặc khóa tài khoản không còn sử dụng tại `/admin/users`.
4. Trong trang quản trị **Quản lý Đề thi** (`/admin/exams`), bật công khai (`Công khai`) đối với các đề `Mock Test 01..04 (LR/SW)` bạn muốn trình diễn (mặc định seed giữ `is_public = FALSE`).
5. Nếu bạn chỉ cần bootstrap một lần, sau khi đăng nhập `/admin/login` thành công bạn có thể giữ hoặc gỡ `BOOTSTRAP_ADMIN_PASSWORD` khỏi Render Environment (hoặc đổi mật khẩu trực tiếp tại `/profile` bất kỳ lúc nào mà không bị ghi đè khi khởi động lại), và xóa biến mật khẩu tạm khỏi phiên PowerShell cục bộ:

```powershell
Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
```

---

## 4. Kiểm tra đối chiếu sau Import trên Neon (READ-ONLY)

```sql
SELECT COUNT(*) AS table_count FROM information_schema.tables WHERE table_schema = 'public'; -- Ky vong >= 16
SELECT exam_code, title, is_public FROM exams ORDER BY id;
SELECT COUNT(*) AS total_questions FROM questions;
SELECT COUNT(*) AS total_stimuli FROM stimuli;
SELECT COUNT(*) AS total_media_assets FROM media_assets;
SELECT COUNT(*) AS orphan_eq FROM exams_questions eq
LEFT JOIN exams e ON e.id = eq.exam_id LEFT JOIN questions q ON q.id = eq.question_id
WHERE e.id IS NULL OR q.id IS NULL; -- Ky vong 0
```
