# QA TEST EVIDENCE & TESTER SIGN-OFF – GOTOEIC (WP-8)

> **Quy định trung thực:** Mục 1 chỉ ghi kết quả thực thi tự động đã chạy thành công trên máy build. Mục 2 và Mục 3 dành cho **QA Tester thủ công** điền sau khi trực tiếp chạy trên Google Chrome, Microsoft Edge, Postman và PostgreSQL 18 live. **Không tự điền trước khi test thực tế.**

---

## 1. Bằng chứng Kiểm thử Tự động (Automated QA – Đã xác minh)

*(Sẽ được cập nhật con số sau lần sửa lỗi WP-8 & final build cuối cùng ở bước Verification.)*

| Hạng mục | Lệnh thực thi | Kết quả | Thời gian | Phạm vi / Điều kiện |
|---|---|---|---|---|
| **Backend Pre-WP-8 Baseline** | `Set-Location backend; .\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop" "-DargLine=-javaagent:...byte-buddy-agent-1.18.15.jar"` | **PASS (`100/100`)** | 41.883 s | 22 class test trên H2 `MODE=PostgreSQL`, 0 failures, 0 errors, 0 skipped |
| **Frontend Pre-WP-8 Vite Build** | `Set-Location frontend; npm run build` | **PASS (exit `0`)** | 35.18 s | 1.619 modules -> `802.79 kB` main bundle (kích hoạt xử lý `DEF-005` tối ưu lazy chunk) |
| **Backend WP-8 Post-Fix Suite** | `Set-Location backend; .\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"` | **PASS (`100/100`)** | 37.589 s | 22 class test trên H2 `MODE=PostgreSQL` (`83` main + `23` test files), 0 failures, 0 errors, 0 skipped, chạy bằng `<argLine>` cấu hình sẵn trên `pom.xml`; bổ sung check route `SpaRoutingTest` & `SwaggerDocTest` v2.0.0 |
| **Frontend WP-8 Post-Fix Build** | `Set-Location frontend; npm run build` | **PASS (exit `0`)** | 3.28 s | 1.620 modules -> `265.71 kB` (`80.31 kB` gzip) main bundle (-66.9%), tách chunk Admin (`AdminDashboardPage` `222.54 kB`, `ExamRoomPage` `42.67 kB`, v.v.), **0 cảnh báo >500 kB** |
| **Frontend Post-Cleanup Verification Build** | `Set-Location frontend; npm run build` | **PASS (exit `0`)** | 4.47 s | 1.620 modules -> `265.71 kB` (`80.31 kB` gzip) main bundle + đủ 73 tệp Mock Test 01 & 5 SVG sang `backend/src/main/resources/static/` sau khi tái cấu trúc repo |
| **Backend Post-Cleanup Suite** | `Set-Location backend; .\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"` | **PASS (`100/100`)** | 57.723 s | 22 class test thực thi (`82` main + `23` test files sau xóa `SubmitRequest.java`), xác minh `database/schema/gotoeic.sql`, `database/seed/*`, `docs/api/openapi.json` & `static/index.html` mới nhất |
| **Frontend WP-8.1 Handoff Build** | `Set-Location frontend; npm run build` | **PASS (exit `0`)** | 4.13 s | Node `v24.14.0` / `npm 11.21.0`, `1.620` modules -> `265.71 kB` main chunk, 0 cảnh báo `> 500 kB` |
| **Backend WP-8.1 Handoff Suite** | `Set-Location backend; .\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"` | **PASS (`100/100`)** | 01:11 min | Xác minh `SwaggerDocTest` và toàn bộ 22 test classes sau khi chuẩn hóa `docs/api/openapi.json` (`securitySchemes`), Postman & QA docs |

---

## 2. Xác minh Tính toàn vẹn Database QA PostgreSQL 18 (`toeic_web_qa` – READ-ONLY)

Tester hoặc Chủ dự án chạy truy vấn **READ-ONLY** trên database QA riêng **`toeic_web_qa`** (TUYỆT ĐỐI KHÔNG chạy ghi/QA trên `toeic_web_db`) trước và sau đợt kiểm thử thủ công để xác minh `GOTOEIC_MOCK_TEST_01` nguyên vẹn:

| Chỉ số cần kiểm tra | Giá trị chuẩn trước QA | Giá trị thực tế sau QA | Trạng thái |
|---|---|---|---|
| Số bảng trong DB (`public`) | 16 bảng | *(Tester điền)* | `NOT RUN` |
| Đề `GOTOEIC_MOCK_TEST_01` (`is_public`) | Tồn tại 1 bản ghi, `TRUE` | *(Tester điền)* | `NOT RUN` |
| Số câu hỏi gắn `GOTOEIC_MOCK_TEST_01` | 219 câu (100L + 100R + 11S + 8W) | *(Tester điền)* | `NOT RUN` |
| Số `exam_sections` của Mock Test 01 | 4 sections (45/75/20/60 phút) | *(Tester điền)* | `NOT RUN` |
| Số `stimuli` gốc của Mock Test 01 | 42 stimuli | *(Tester điền)* | `NOT RUN` |
| Số tệp media vật lý Mock Test 01 (`media/mock01/`) | 73 tệp (13 JPG + 60 MP3) | *(Tester điền)* | `NOT RUN` |

### 2.1 Nhật ký Xác minh Kết nối `toeic_web_qa` & Biến động Dữ liệu QA

- **Lệnh kiểm tra kết nối trước khi test:** `Write-Host $env:DB_URL` -> *(Tester dán `jdbc:postgresql://localhost:5432/toeic_web_qa`, che mật khẩu)*
- **Database thực tế trong `pg_stat_activity`:** `datname = __________` *(Bắt buộc là `toeic_web_qa`, không phải `toeic_web_db`)*
- **Dữ liệu phát sinh dự kiến trên `toeic_web_qa` sau QA (users `qa_*`, questions `QA_*`, exams `QA_EXAM_01`, `exam_results` QA):** *(Tester tóm tắt số bản ghi thêm/xóa sau khi kết thúc phiên QA)*

---

## 3. Nhật ký Thực hiện & Ảnh chụp của QA Tester (Manual QA)

### 3.1 Checklist Trình duyệt & Responsive Viewports

| Trình duyệt / Viewport | Nhóm test đã chạy | Số case PASS / FAIL | Tên ảnh chụp / Video bằng chứng (`docs/evidence/...`) | Trạng thái |
|---|---|---|---|---|
| **Google Chrome** – `1920x1080` | | | | `NOT RUN` |
| **Microsoft Edge** – `1920x1080` | | | | `NOT RUN` |
| **Desktop** – `1440x900` | | | | `NOT RUN` |
| **Laptop** – `1366x768` | | | | `NOT RUN` |
| **Tablet** – `768x1024` | | | | `NOT RUN` |
| **Mobile** – `390x844` | | | | `NOT RUN` |
| **Mobile** – `375x667` | | | | `NOT RUN` |
| **Postman Collection Runner** | | | | `NOT RUN` |

### 3.2 Quy định chụp ảnh bằng chứng (Screenshot Guidelines cho Tester)
Khi chạy xong mỗi nhóm hoặc phát hiện lỗi, Tester lưu ảnh/video vào thư mục cục bộ (không commit bí mật/token/cookie):
1. Che mờ hoặc cắt bỏ thanh cookie / `X-CSRF-TOKEN` / email cá nhân nhạy cảm trước khi gửi báo cáo.
2. Đặt tên theo quy tắc `<TestCaseID>_<Browser>_<Result>.png`, ví dụ `TC-STU-03_Chrome_PASS.png`, `TC-ADM-01_Edge_PASS.png`, `BUG-T01_Mobile375.png`.
3. Chụp tối thiểu 1 ảnh cho mỗi nhóm:
   - Màn hình đăng nhập / chặn 429 / ConfirmModal đăng xuất
   - Phòng thi 4 kỹ năng (Listening có ảnh/audio, Speaking có recording uploaded, Writing có keyword & save draft, Reading Part 7)
   - Màn hình Kết quả & Lịch sử chi tiết
   - Admin Dashboard Chart.js, Admin Import Preview/Confirm, Admin Export file mở trên Excel không lỗi UTF-8
   - Responsive Mobile `375px` và chặn `HTTP 403` khi Student vào `/admin`.

---

## 4. Phiếu Ký Xác nhận Bàn giao Kiểm thử Thủ công (Tester Sign-Off)

- **Họ tên QA Tester:** *(Chưa thực hiện)*
- **Ngày bắt đầu / Ngày hoàn tất:** *(Chưa thực hiện)*
- **Tổng số Test Case thực hiện:** `0 / 52` (`PASS: 0` · `FAIL: 0` · `BLOCKED: 0` · `NOT RUN: 52`)
  - **Bắt buộc (`50` case):** `0 / 50` (`Critical: 0/26`, `High: 0/20`, `Medium: 0/4`)
  - **Điều kiện (`1` case – `TC-AUTH-10` khi có SMTP):** `NOT RUN`
  - **Khuyến nghị (`1` case – `TC-UI-07`):** `NOT RUN`
- **Tổng số Defect (`BUG-Txx`) mở / đã đóng / Retest:** `0 mở · 0 đã đóng · Retest: CHƯA CHẠY`
- **Đánh giá của Tester về điều kiện Release:** `PENDING (NOT READY FOR PRODUCTION)`
- **Ghi chú / Hạn chế chấp nhận:**
