# QA DEFECT LOG & CODEBASE AUDIT FINDINGS – GOTOEIC (WP-8)

> **Nguyên tắc kiểm soát:** Tất cả phát hiện dưới đây được xác thực trực tiếp trên source code và test suite của dự án GoToeic. Các mục kiến trúc/môi trường cần phê duyệt schema hoặc thông tin bí mật ngoài phạm vi không được tự ý sửa.

## 1. Danh sách Defect xác nhận cần xử lý trong WP-8

| Defect ID | Severity | Area | Hiện tượng & Vị trí | Nguyên nhân gốc (Root Cause) | Trạng thái | Hướng xử lý & Kiểm thử hồi quy |
|---|---|---|---|---|---|---|
| **DEF-001** | **MEDIUM** | Frontend UI / Routing | Điều hướng giữa `/admin/stimuli` và `/admin/media` qua link Router không tự động đổi tab hiển thị (`Stimuli` <-> `Thư viện Media`) | [AdminStimulusMediaPage.jsx](../../frontend/src/pages/admin/AdminStimulusMediaPage.jsx#L124-L126) chỉ khởi tạo `activeTab` một lần bằng `useState(location.pathname === '/admin/media' ? 'media' : 'stimuli')` và chưa có `useEffect` lắng nghe thay đổi của `location.pathname` | `FIXED & VERIFIED (BUILD)` | Đã bổ sung `useEffect` đồng bộ `activeTab` theo `location.pathname`; xác minh `npm run build` PASS (`3.28s`), test thủ công `TC-ADM-06` chờ Tester |
| **DEF-002** | **MEDIUM** | Frontend Analytics / WP-5 | [ProgressPage.jsx](../../frontend/src/pages/ProgressPage.jsx#L32-L79) tính cả bài nộp `SPEAKING`/`WRITING` thuần (mà Backend lưu giá trị giữ chỗ `score = 0.0`, không phải điểm trắc nghiệm) vào `avgScore` thang `0–10` | Công thức lấy toàn bộ mảng `history` chia đều thay vì tách lượt thi trắc nghiệm (`MCQ`) và hiển thị số lượt nộp S&W riêng biệt | `FIXED & VERIFIED (BUILD)` | Đã tách `mcqAttempts` (loại bỏ placeholder S&W `0.0`) và bổ sung thẻ đếm `Speaking / Writing đã nộp`; hiển thị `—` nếu chưa có lượt MCQ; chờ Tester kiểm `TC-STU-12` |
| **DEF-003** | **MEDIUM** | QA Integration / Postman | [GoToeic.postman_collection.json](../api/GoToeic.postman_collection.json) không hoạt động với Backend hiện tại | Collection cũ thiếu bước gọi `GET /api/auth/csrf` và chưa gắn header `X-CSRF-TOKEN` cho các request ghi (`POST`/`PUT`/`PATCH`/`DELETE`), dẫn tới bị `CsrfInterceptor` / `csrfProtectionFilter` chặn HTTP `403` ngay ở bước Login | `FIXED` | Đã cập nhật Postman Collection đồng bộ bước `0.1 Get CSRF Token`, tự refresh CSRF sau Login/Logout và bổ sung đủ request WP-4/WP-5/WP-6/WP-7 không chứa secret thật; chờ Tester chạy `TC-SEC-10` |
| **DEF-004** | **MEDIUM** | Technical Documentation | [openapi.json](../api/openapi.json), [README.md](../../README.md) và [KIEM_THU.md](KIEM_THU.md) lạc hậu so với thực tế | Các tài liệu vẫn ghi kiến trúc HTML/Bootstrap cũ (`admin.html`, `Tests run: 25`, mô tả mật khẩu plaintext và lỗi cũ chưa sửa) | `FIXED & VERIFIED` | Đã đồng bộ `docs/api/openapi.json` (`3,638` dòng từ SpringDoc `/v3/api-docs` v2.0.0) xác minh bởi `SwaggerDocTest`, và viết lại `README.md` & `docs/qa/KIEM_THU.md` |
| **DEF-005** | **LOW** | Frontend Performance | Bundle JS chính của Vite đạt `802.79 kB` (`218.53 kB` gzip), vượt ngưỡng cảnh báo `500 kB` và tải mã Admin + `Chart.js` cả khi người dùng chỉ vào trang công khai | [App.jsx](../../frontend/src/App.jsx) import tĩnh toàn bộ các màn hình Admin, biểu đồ `chart.js` và các trang nặng (`ExamRoomPage`, `ExamResultPage`) | `FIXED & VERIFIED (BUILD)` | Đã áp dụng `React.lazy` + `Suspense` trong `App.jsx`: bundle chính giảm từ `802.79 kB` xuống **`265.71 kB`** (`80.31 kB` gzip, giảm `66.9%`), hết cảnh báo Vite `> 500 kB`, giữ nguyên route & `SpaRoutingTest` PASS |
| **DEF-006** | **LOW** | Maintainability / Maven Build | (1) `AdminPendingModulePage.jsx` là file không còn được tham chiếu;<br>(2) [pom.xml](../../backend/pom.xml) chưa cấu hình `maven-surefire-plugin` cho `byte-buddy-agent` | (1) Đã thay thế ở WP-7 bằng `AdminImportExportPage`;<br>(2) Chạy `mvnw test` mặc định không truyền `-DargLine` khiến JDK 21 phát cảnh báo Mockito self-attach | `FIXED & VERIFIED` | Đã xóa `AdminPendingModulePage.jsx` và cấu hình `<argLine>` trong `pom.xml`: chạy `.\mvnw.cmd clean test` (không cần `-DargLine`) PASS **`100/100`** trong `37.589s`, 0 cảnh báo Mockito |

---

## 2. Nợ kỹ thuật / Thiết kế chấp nhận (Không tự ý sửa Schema hoặc Kiến trúc)

| Item ID | Severity | Area | Mô tả kiểm tra thực tế | Lý do giữ nguyên trong WP-8 |
|---|---|---|---|---|
| **ARCH-001** | **LOW** | Database / Media | [MediaAssetDAOImpl.java](../../backend/src/main/java/com/nhom5/toeicbackend/dao/MediaAssetDAOImpl.java#L108-L157): bảng `stimuli` liên kết bằng cả FK `media_asset_id` lẫn `audio_url`/`image_url`, trong khi bảng `questions` đang kiểm tra tham chiếu bằng so khớp chuỗi `q.audio_url = m.file_path OR q.image_url = m.file_path`. | An toàn với đường dẫn upload quản lý bằng UUID bất biến (`/api/media/files/...`). Thêm FK mới trên `questions` cần ALTER TABLE PostgreSQL 18 (chưa được phê duyệt schema migration). |
| **ARCH-002** | **LOW** | Backend Performance | [ExamController.java](../../backend/src/main/java/com/nhom5/toeicbackend/controller/ExamController.java#L57-L281): `GET /api/exams` gọi `questionDAO.getCAUHOI(exam.getId())` và `examSectionDAO.findByExamId` theo từng đề công khai (N+1 queries). | Với số lượng đề hiện tại độ trễ rất thấp; màn hình quản trị WP-6.4 (`GET /api/admin/exams`) và `AdminExportService` đã tách riêng sang SQL tổng hợp/batch. Ghi nhận để tối ưu khi số lượng đề public vượt 50–100 đề. |
| **ARCH-003** | **INFO** | Analytics CSV Design | [AdminExportService.java](../../backend/src/main/java/com/nhom5/toeicbackend/service/AdminExportService.java#L451-L480): Export Analytics `.xlsx` có 5 worksheet riêng, trong khi `.csv` chuẩn hóa về một bảng phẳng 5 cột (`section, category, label, value, extra`) có UTF-8 BOM & escape công thức (`'`). | Hạn chế cố hữu của định dạng CSV (chỉ chứa 1 bảng/file). Hoạt động đúng thiết kế và đã có test verify số liệu khớp 1:1. |

---

## 3. Hạng mục phụ thuộc môi trường / Kiểm thử thủ công bởi Tester

| Gate ID | Scope | Tình trạng hiện tại | Yêu cầu để đóng |
|---|---|---|---|
| **ENV-001** | UI trình duyệt & PostgreSQL 18 Live | Chưa kiểm thử tương tác toàn diện Chrome/Edge trực tiếp trên PostgreSQL 18 live (JUnit sử dụng H2 `MODE=PostgreSQL`) | Tester thực hiện bộ [QA_TEST_CASES.md](QA_TEST_CASES.md) trên Chrome & Edge, kết nối PostgreSQL 18 thật (không làm hỏng Mock Test 01) |
| **ENV-002** | Gmail SMTP thực tế (WP-4B) | Mới kiểm thử với mock `JavaMailSender` (xác minh cấu hình, anti-enumeration, không lộ token/log); chưa gửi thư tới Gmail thật ngoài môi trường dev | Chủ dự án/Tester kiểm thử với biến `MAIL_*` & App Password hợp lệ nếu triển khai gửi email thật |
| **ENV-003** | WP-5 Student Stats & Leaderboard | Phần Practice/4 kỹ năng/Submission/History chi tiết đã hoàn thiện (`70%` WP-5), riêng `GET /api/stats/users/{id}` và `GET /api/leaderboard` chưa được triển khai trong Backend | Chấp nhận hiển thị ghi chú trung thực trên `ProgressPage.jsx` (`PendingApiBanner`) hoặc lên lịch bổ sung ở WP sau |
| **ENV-004** | Cookie `Secure` & Production HTTPS | `application.properties.example` bật `HttpOnly=true`, `SameSite=Lax`, **chưa cấu hình** `server.servlet.session.cookie.secure=true` hay TLS HTTPS vì môi trường local chạy HTTP `:8080`; `AuthController.logout` dùng `ResponseCookie` chưa gắn `.secure()` động | Khi deploy Production qua HTTPS bắt buộc bật `cookie.secure=true` + forward headers; hiện đánh dấu `NOT READY FOR PRODUCTION` |
| **DOC-001** | `OpenApiConfig.java` Dynamic Security Schemes | `docs/api/openapi.json` đã được bổ sung tĩnh `sessionAuth` (`JSESSIONID`) và `csrfToken` (`X-CSRF-TOKEN`), nhưng `OpenApiConfig.java` (dòng `20–26`) chưa khai báo `Components.securitySchemes` trong bean Java nên `/v3/api-docs` runtime (hoặc chạy `-DsyncOpenApiDocs=true`) sẽ chưa tự xuất 2 scheme này | Đề xuất cập nhật `OpenApiConfig.java` ở WP Backend tiếp theo nếu cần giữ đồng bộ tự động qua `-DsyncOpenApiDocs=true` (WP-8.1 không sửa Java source) |

---

## 4. Mẫu báo lỗi dành cho Tester (Khi phát hiện lỗi trong kiểm thử thủ công)

Khi thực hiện test case trong `QA_TEST_CASES.md` và gặp `FAIL`, Tester thêm một dòng mới với mã `BUG-T01`, `BUG-T02`, ... theo mẫu sau:

```markdown
### [BUG-T01] Tiêu đề lỗi ngắn gọn
- **Test Case ID:** TC-xxx
- **Severity:** Critical / High / Medium / Low
- **Environment:** Chrome / Edge [version], Viewport [px], Backend localhost:8080 + PostgreSQL 18
- **Account Role:** Guest / STUDENT / ADMIN
- **Steps to Reproduce:**
  1. ...
  2. ...
- **Actual Result:** ...
- **Expected Result:** ...
- **Console / Network Error (HTTP status + response JSON):** ... (che CSRF/Cookie/Password)
- **Screenshot / Video Evidence:** `docs/evidence/BUG-T01.png`
- **Status:** OPEN
```
