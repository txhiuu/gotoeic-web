# ROLLBACK & BACKUP GUIDE – RENDER + NEON + R2 (WP-F)

---

## 1. Sao lưu Neon PostgreSQL trước mỗi lần thay đổi dữ liệu / nâng cấp

Sử dụng **Direct Connection** (không qua `-pooler`) khi chạy `pg_dump` để đảm bảo nhất quán snapshot:

```powershell
New-Item -ItemType Directory -Force -Path .\backups | Out-Null
$ts = Get-Date -Format "yyyyMMdd_HHmmss"
$sec = Read-Host -AsSecureString "Nhap mat khau Neon Direct Connection"
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
try { $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }

$NeonDirectUrl = "postgresql://<NEON_ROLE>@<DIRECT_HOST>/<DB_NAME>?sslmode=require"
pg_dump "$NeonDirectUrl" --no-owner --no-privileges -F p -f ".\backups\neon_prod_backup_$ts.sql"

Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
```

> **Tuyệt đối không dùng** các lệnh `DROP`, `TRUNCATE`, hay restore đè trực tiếp lên `toeic_web_db` hoặc `toeic_web_qa`.

---

## 2. Rollback Application trên Render

1. Vào **Render Dashboard → Service `gotoeic-web` → Events**.
2. Chọn bản **Deploy** ổn định gần nhất trước đó → nhấn **Rollback to this deploy** (hoặc deploy lại commit Git ổn định trước đó).
3. Kiểm tra lại `GET /api/health` trả HTTP `200` và test đăng nhập cùng danh sách đề.

---

## 3. Rollback Database trên Neon

- **Nhánh 1 – Point-in-Time Restore (Branching của Neon):** Neon hỗ trợ tạo branch tại thời điểm (timestamp/LSN) ngay trước sự cố mà không phá hủy dữ liệu hiện tại — khuyến nghị dùng tính năng **Branches** trên Neon Console để khôi phục không rủi ro rồi đổi `DB_URL` sang branch sạch nếu cần.
- **Nhánh 2 – Khôi phục từ file `pg_dump` sang database mới:** Tạo database mới trên Neon rồi `psql` nạp từ `.\backups\neon_prod_backup_<ts>.sql`, kiểm chứng đủ `16` bảng trước khi trỏ `DB_URL` trên Render sang DB mới.

---

## 4. Xử lý sự cố thường gặp khi vận hành Demo

| Triệu chứng | Nguyên nhân khả dĩ | Cách khắc phục |
|---|---|---|
| Container crash ngay lúc boot với `IllegalStateException` | Thiếu `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` hoặc `R2_*`, hoặc vẫn truyền URL `localhost` / `sslmode=disable` | Kiểm tra lại Env Vars trên Render Dashboard (nhớ bỏ ngoặc kép thừa, bật `sslmode=require` cho Neon). |
| Lỗi `500` hoặc timeout khi tải trang lần đầu sau 15 phút | Render Free spin down + Neon Free autosuspend cần ~30–60s khởi động lại | Chờ ~1 phút rồi tải lại; không giữ `keepalive` giả trên health check. |
| Phiên đăng nhập tự mất sau khi deploy lại | `HttpSession` lưu trong RAM trên Render Free 1 instance | Hành vi bình thường của Free tier; đăng nhập lại để lấy session mới. |
| Upload ghi âm Speaking báo lỗi `500` | Sai `R2_ENDPOINT` / `R2_BUCKET` / thiếu quyền R2 API token | Kiểm tra `R2_ENDPOINT` dạng `https://<accountId>.r2.cloudflarestorage.com` (không gắn tên bucket vào cuối endpoint) và quyền Object Read & Write. |
| Quên mật khẩu không gửi email | Render Free chặn cổng outbound SMTP `587/465/25` hoặc `APP_MAIL_ENABLED=false` | Kiểm tra log `[WP-4B SMTP ERROR]`; với demo miễn phí, Admin có thể đặt/hỗ trợ kiểm tra hoặc dùng môi trường có SMTP API HTTPS. |
