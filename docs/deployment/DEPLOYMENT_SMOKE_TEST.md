# LIVE DEPLOYMENT SMOKE TEST CHECKLIST (WP-F PHASE 7)

**Mục đích:** Xác nhận ứng dụng chạy thật trên Render + Neon + Cloudflare R2 sau khi cấp URL công khai.  
**Trạng thái hiện tại:** **`18 / 18 BLOCKED (CHƯA CHẠY)`** — Do chưa có Render Web Service URL, Neon DB URL và Cloudflare R2 credentials live trong phiên này; chủ dự án thực thi và cập nhật kết quả thực tế sau bước Deploy.

*(Tuyệt đối không đánh dấu `PASS` nếu chưa tự truy cập URL thật và quan sát đủ Header / Status / DB persistence.)*

---

## Bảng kiểm thử DEP-01 .. DEP-18

| ID | Nội dung kiểm tra | Cách thực hiện trên URL Render (`https://<app>.onrender.com`) | Kết quả mong đợi | Trạng thái hiện tại |
|---|---|---|---|---|
| **DEP-01** | Truy cập trang chủ | Mở `https://<app>.onrender.com/` | HTTP `200`, giao diện React tải đầy đủ | `BLOCKED` *(chưa có URL Render live)* |
| **DEP-02** | Refresh route nội bộ | Vào `/leaderboard` hoặc `/exams/1` rồi nhấn `F5` | HTTP `200` (`WebConfig` forward `/index.html`), không lỗi `404` | `BLOCKED` |
| **DEP-03** | Static CSS/JS & Media | Mở DevTools Network khi tải trang và mở Mock Test 01–04 | JS/CSS và `/media/mock01..04/...` tải HTTP `200` | `BLOCKED` |
| **DEP-04** | Kết nối API cơ bản | `GET /api/exams` & `GET /api/auth/csrf` | HTTP `200`, trả danh sách đề công khai và `csrfToken` | `BLOCKED` |
| **DEP-05** | Đăng ký / Đăng nhập | Đăng ký tài khoản mới + đăng nhập Admin/Student | HTTP `200`, chuyển trạng thái đăng nhập thành công | `BLOCKED` |
| **DEP-06** | Session Cookie flags | Kiểm tra Response Header `Set-Cookie` khi login/csrf | `JSESSIONID` có đủ `HttpOnly`, `Secure`, `SameSite=Lax` | `BLOCKED` |
| **DEP-07** | Bảo vệ CSRF HTTPS | Gửi `POST /api/auth/profile` thiếu `X-CSRF-TOKEN` rồi gửi kèm token | Thiếu token trả HTTP `403`; có token trả `200` | `BLOCKED` |
| **DEP-08** | Phân quyền Admin | Dùng tài khoản `STUDENT` gọi `GET /api/admin/exams` | HTTP `403 Forbidden` | `BLOCKED` |
| **DEP-09** | Nạp danh sách & chi tiết đề | Vào đề công khai `GOTOEIC_MOCK_TEST_01_LR` (hoặc `03_LR`) | Đủ câu hỏi/stimuli, `correctAnswer` bị `null` trước khi nộp | `BLOCKED` |
| **DEP-10** | Làm bài & Nộp bài MCQ | Chọn đáp án và nộp bài qua `POST /api/exam/submit` | HTTP `200`, chấm điểm server-side chuẩn xác | `BLOCKED` |
| **DEP-11** | Xem lịch sử & chi tiết | Vào `/history`, mở chi tiết bài vừa nộp (`GET /api/history/{id}/details`) | Đầy đủ đáp án đúng, giải thích & câu đã làm | `BLOCKED` |
| **DEP-12** | Speaking / Writing Flow | Mở đề SW, thu âm Speaking và lưu nháp Writing rồi nộp | Upload thành công, submit ghi nhận `selfEvaluationOnly=true` | `BLOCKED` |
| **DEP-13** | Audio R2 Persistence & Auth | Tài khoản B thử tải `/api/media/recordings/{file}` của tài khoản A; redeploy xong tải lại bằng chính tài khoản A | Tài khoản khác bị `403`; chủ sở hữu phát audio `200/206` sau redeploy | `BLOCKED` |
| **DEP-14** | Admin quản lý dữ liệu | Admin bật/tắt `is_public`, sửa câu hỏi hoặc upload Media R2 | Cập nhật lưu bền vững trên Neon & R2 | `BLOCKED` |
| **DEP-15** | Reload sau khi Logout | Bấm Đăng xuất (`POST /api/auth/logout`) rồi gọi `/api/auth/me` hoặc F5 | Cookie `JSESSIONID` bị xóa (`Max-Age=0; Secure`), `/api/auth/me` trả `401` | `BLOCKED` |
| **DEP-16** | Database Persistence | Khởi động lại service trên Render (`Restart`) rồi kiểm tra lịch sử thi | Dữ liệu trong Neon giữ nguyên (`HttpSession` mất là đúng thiết kế Free tier, cần login lại) | `BLOCKED` |
| **DEP-17** | Health Check | `GET https://<app>.onrender.com/api/health` | HTTP `200`, `{"status":"UP","service":"gotoeic-backend"}` | `BLOCKED` |
| **DEP-18** | Không lộ Secret | Kiểm tra Render Logs & HTTP response lỗi (`404`/`500`) | Không lộ stacktrace, `DB_PASSWORD`, `R2_SECRET_KEY`, `DB_URL` hay `csrfToken` | `BLOCKED` |

---

## Lệnh PowerShell kiểm tra nhanh không ghi dữ liệu (chạy sau khi có URL Render)

```powershell
$BaseUrl = "https://<TEN_SERVICE_CUA_BAN>.onrender.com"
Invoke-RestMethod "$BaseUrl/api/health"
Invoke-WebRequest -Uri "$BaseUrl/" -UseBasicParsing | Select-Object StatusCode
Invoke-WebRequest -Uri "$BaseUrl/leaderboard" -UseBasicParsing | Select-Object StatusCode
Invoke-RestMethod "$BaseUrl/api/exams" | Select-Object -First 3 examCode, title, isPublic
```
