# REQUIREMENT TRACEABILITY MATRIX – GOTOEIC

Tài liệu này trích xuất toàn bộ đầu việc từ **Kế hoạch tổng thể 6 tuần**, **Báo cáo chi tiết Tuần 1 đến Tuần 6**, **21 Use Cases** và **Bảng lỗi #1–#18** trong Báo cáo hoàn thiện, đối chiếu trực tiếp với trạng thái thực tế trong source code và CSDL của dự án GoToeic.

**Quy ước phân loại trạng thái:**
- `COMPLETED` – Đã triển khai đầy đủ đúng yêu cầu, chạy/kiểm thử được trên code thật.
- `PARTIALLY COMPLETED` – Đã triển khai một phần, còn thiếu nghiệp vụ phụ, chưa nối FE–BE hoặc mới làm 1 vế.
- `NOT IMPLEMENTED` – Chưa có trong code thật (hoặc chỉ là chữ tĩnh/mockup HTML không gọi API).
- `BROKEN` – Đã có code nhưng đang lỗi chức năng/logic khi chạy thực tế.
- `NEEDS IMPROVEMENT` – Chạy được cơ bản nhưng còn sai chuẩn bảo mật, đồng bộ, UX hoặc thiếu kiểm soát ràng buộc.

---

## 1. Tổng hợp nhanh theo trạng thái

| Nguồn đối chiếu | Tổng mục | COMPLETED | PARTIALLY COMPLETED | BROKEN | NEEDS IMPROVEMENT | NOT IMPLEMENTED |
|---|---:|---:|---:|---:|---:|---:|
| Yêu cầu Kiến trúc & ReactJS bắt buộc (Revision 09/12) | 10 | 10 | 0 | 0 | 0 | 0 |
| Kế hoạch 6 tuần (Master Plan) | 18 | 5 | 10 | 0 | 1 | 2 |
| Báo cáo Tuần 1 (31/10) | 13 | 5 | 5 | 0 | 2 | 1 |
| Báo cáo Tuần 2 (07/11) | 22 | 9 | 10 | 1 | 1 | 1 |
| Báo cáo Tuần 3 (14/11) | 13 | 3 | 6 | 2 | 2 | 0 |
| Báo cáo Tuần 4 (21/11) | 17 | 5 | 6 | 3 | 2 | 1 |
| Báo cáo Tuần 5 (28/11) | 15 | 1 | 5 | 0 | 0 | 9 |
| Báo cáo Tuần 6 (05/12) | 13 | 3 | 4 | 1 | 1 | 4 |
| Use Cases Báo cáo hoàn thiện (UC-01..21) | 21 | 6 | 10 | 1 | 0 | 4 |
| **Tổng cộng (không tính bảng Bug #1–#18)** | **142** | **47** | **56** | **8** | **9** | **22** |

---

## 1A. Truy vết Yêu cầu Bắt buộc: ReactJS Frontend & Kiến trúc (Revision 09/12/2026)

| ID | Yêu cầu bắt buộc mới | Nhóm | File / Module đích | Thực trạng hiện tại | Trạng thái (Sau WP-1) | Work Package |
|---|---|---|---|---|---|---|
| REQ-FE-01 | Frontend chính thức dùng **ReactJS + Vite** | Frontend | `frontend/package.json`, `frontend/vite.config.js`, `frontend/src/` | Đã khởi tạo ReactJS 18 + Vite 6 trong `frontend/` (`npm run build` thành công) | COMPLETED | WP-1 (Done) |
| REQ-FE-02 | Styling bằng **Tailwind CSS** (không tiếp tục phát triển Bootstrap/Vanilla JS) | Frontend | `frontend/tailwind.config.js`, `frontend/src/index.css` | Toàn bộ giao diện mới dùng Tailwind CSS (`3.4.17`), bỏ Bootstrap & bản `_legacy` | COMPLETED | WP-1 (Done) |
| REQ-FE-03 | Điều hướng đa trang bằng **React Router** | Frontend | `frontend/src/App.jsx`, `frontend/src/components/common/ProtectedRoute.jsx` | Sử dụng `BrowserRouter` + `Routes`/`Route` cho Guest, Student, Admin (không còn ẩn/hiện DOM) | COMPLETED | WP-1 (Done) |
| REQ-FE-04 | Xây dựng **API Client** tập trung + tích hợp **Session Cookie** (`credentials: 'include'`) | Frontend | `frontend/src/api/client.js`, `frontend/src/api/index.js`, `frontend/src/contexts/AuthContext.jsx` | `apiRequest()` chuẩn hóa `credentials: 'include'`, `ApiError`; `AuthContext` tự khôi phục phiên `/api/auth/me` | COMPLETED | WP-1 (Done) |
| REQ-FE-05 | Layout & Component tách biệt cho Guest, Student, Admin (không bỏ sót tính năng đang chạy) | Frontend | `frontend/src/components/layouts/`, `frontend/src/pages/`, `frontend/src/components/common/` | Đã tách `PublicLayout`, `AdminLayout` và 12 pages đầy đủ chức năng đang chạy | COMPLETED | WP-1 (Done) |
| REQ-FE-06 | Trạng thái **Loading, Error, Empty State** chuẩn xác ở các màn hình | Frontend | `frontend/src/components/common/StatusStates.jsx` | Dùng chung `LoadingState`, `ErrorState`, `EmptyState`, `PendingApiBanner`; sửa lỗi crash đọc stream JSON | COMPLETED | WP-1 (Done) |
| REQ-FE-07 | **Không giả lập chức năng** cho các API chưa có trên Backend | Frontend | Toàn bộ `frontend/src/` | Các màn thiếu API (`/forgot-password`, Profile/Progress edit, SW audio/scoring, User/Category/Import-Export) hiển thị `PendingApiBanner` trung thực, không fake state | COMPLETED | WP-1 (Done) |
| REQ-FE-08 | Hỗ trợ đầy đủ **Responsive (PC, Tablet, Mobile)** | Frontend | Các layout & page Tailwind CSS | `PublicLayout` có mobile menu; `AdminLayout` dùng slide-over drawer `< lg`; grid/table responsive | COMPLETED | WP-1 (Done) |
| REQ-FE-09 | **Hợp nhất nguồn Frontend**, loại bỏ việc duy trì 2 bản độc lập (`frontend/` vs `static/`) | Frontend / Infra | `frontend/` -> build ra `backend/src/main/resources/static/` | Đã xóa `frontend/_legacy` & `frontend/admin.html`; `vite build` build trực tiếp vào `backend/src/main/resources/static/` (`emptyOutDir: true`) | COMPLETED | WP-1 (Done) |
| REQ-FE-10 | Quy trình build React tích hợp Spring Boot (chạy cổng 8080 + dev proxy), giữ BE `JdbcTemplate` + `HttpSession` | Infra / Backend | `frontend/vite.config.js`, `WebConfig.java`, `SpaRoutingTest.java` | Dev proxy `/api` -> `:8080`; build phục vụ bởi Spring Boot kèm SPA fallback `WebConfig.java`; `SpaRoutingTest` pass | COMPLETED | WP-1 (Done) |

---

## 2. Đối chiếu Kế hoạch tổng thể 6 tuần (Master Schedule)

| ID | Tuần KH | Mô tả nhiệm vụ kế hoạch | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| MP-01 | Tuần 1 | Họp nhóm, chốt công nghệ (Spring Boot + React) | Docs / Setup | `backend/pom.xml`, `frontend/` | BE dùng Spring Boot; FE đã chuyển hoàn toàn sang ReactJS + Vite + Tailwind ở WP-1 (BE giữ `JdbcTemplate` + `HttpSession`) | COMPLETED | Đạt thống nhất công nghệ sau WP-1 |
| MP-02 | Tuần 1 | Phân tích nghiệp vụ, vẽ Use Case/Sequence/Activity/Class/ERD | Docs | Tài liệu `.docx` | Đã có hình & mô tả trong `BaoCao_HoanThien_Nhom05.docx` | PARTIALLY COMPLETED | ERD 5 bảng lệch với SQL 8 bảng |
| MP-03 | Tuần 1 | Thiết kế CSDL PostgreSQL, phác thảo UI, setup Github | Database / Frontend | `gotoeic.sql`, Git repo | Có Git repo & `gotoeic.sql` 8 bảng | COMPLETED | Khởi tạo nền tảng đã có |
| MP-04 | Tuần 2 | Code API Đăng ký, Đăng nhập, phân quyền JWT | Backend | `AuthController`, `DangNhapController`, `LoginAttemptServiceImpl`, `AdminInterceptor` | Dùng **`HttpSession` + `AdminInterceptor`** (theo kiến trúc dự án); WP-2 đã đồng bộ session cho `DangNhapController` và bổ sung khóa 429 lưu DB | PARTIALLY COMPLETED | Không chuyển sang JWT; mở rộng hồ sơ/quên MK ở WP-4 và quản lý User ở WP-6 |
| MP-05 | Tuần 2 | Xây dựng cấu trúc Frontend (React + Vite + Tailwind) | Frontend | `frontend/src/`, `backend/src/main/resources/static/` | Đã hoàn thành chuyển đổi toàn bộ sang React + Vite + Tailwind + React Router tại WP-1 và xóa bản HTML cũ | COMPLETED | Hoàn tất ở WP-1 |
| MP-06 | Tuần 2 | Ghép nối API Auth | Frontend / Backend | `frontend/src/api/index.js`, `AuthContext.jsx`, `AuthPage.jsx`, `AdminLoginPage.jsx` | Phía FE đã ghép đầy đủ Login/Logout/Register (sửa lỗi stream JSON) + tự gọi `GET /api/auth/me` khi mở trang | COMPLETED | Phần bảo mật/anti-bruteforce phía BE tách theo WP-2 (`W2-4`, `Bug #2`) |
| MP-07 | Tuần 3–4 | Backend: API CRUD Đề thi & Câu hỏi cho Admin | Backend | `ExamController`, `QuestionController` | Có CRUD + bảo vệ không xóa đề/câu hỏi đã thi (`409`) + hỗ trợ Part 2 & S/W ở WP-3 | PARTIALLY COMPLETED | Chưa chọn nhiều câu khi tạo đề & `PUT` câu hỏi vẫn 1 `examId` (làm ở WP-6) |
| MP-08 | Tuần 3–4 | Backend: API lấy danh sách đề, chi tiết đề (phân trang, tìm kiếm) | Backend | `ExamController`, `AdminContentController` | `GET /api/exams` phân trang/search/skill; đã tách `/api/admin/exams/{id}` ở WP-2 & thêm `isPublic` ở WP-3 | PARTIALLY COMPLETED | Lọc `is_public` & phân trang câu hỏi bổ sung ở WP-5/WP-6 |
| MP-09 | Tuần 3–4 | Backend: API nộp bài & chấm điểm tự động | Backend | `NopBaiController`, `NopBaiServiceImpl` | Chấm trắc nghiệm + `autoSubmit` hết giờ (0 điểm), chống trùng `submissionId`, trả `correctAnswers` + `explanations` + `details` sau nộp (WP-2) | PARTIALLY COMPLETED | Chưa chấm/lưu bài Speaking & Writing và đồng hồ server (thuộc WP-5) |
| MP-10 | Tuần 3–4 | Backend: API lưu lịch sử làm bài và thống kê kết quả | Backend | `ExamResultController`, `ThongKeController` | Có `/api/history` và `/api/admin/statistics` (chỉ 3 count) | PARTIALLY COMPLETED | Thiếu chi tiết từng câu từ `user_exam_details` & thiếu toàn bộ thống kê điểm/Part/học viên |
| MP-11 | Tuần 3–4 | Frontend: Trang danh sách đề thi (hiển thị, lọc, tìm kiếm) | Frontend | `frontend/src/pages/HomePage.jsx` | Đã tự động gọi `GET /api/exams` khi mở trang, hỗ trợ tìm kiếm, lọc theo kỹ năng và phân trang | COMPLETED | Hoàn tất ở WP-1 |
| MP-12 | Tuần 3–4 | Frontend: Phòng thi (câu hỏi, đếm ngược, chọn đáp án, Next/Prev) | Frontend | `frontend/index.html` | Có timer, palette nhảy câu, chọn đáp án, đánh dấu cờ (RAM) | PARTIALLY COMPLETED | Render tất cả câu 1 lúc (không có Next/Prev); S/W & audio/image chỉ giả lập |
| MP-13 | Tuần 3–4 | Frontend: Trang Kết quả thi (điểm, đúng/sai, xem lại đáp án) | Frontend | `frontend/index.html` | Có kết quả & xem lại ngay sau khi nộp xong | PARTIALLY COMPLETED | Không xem lại được chi tiết từ Lịch sử; không có bộ lọc Sai/Trống/Đánh dấu |
| MP-14 | Tuần 3–4 | Tích hợp & Test luồng Đăng nhập -> Chọn đề -> Làm bài -> Nộp -> Xem điểm | Testing | `LuongNghiepVuTest.java` | Test MockMvc pass ở Backend | PARTIALLY COMPLETED | Luồng E2E trên trình duyệt gãy ở trang chủ chưa tự tải đề & bản `static/` cũ |
| MP-15 | Tuần 4–5 | Code UI Admin, UI kết quả thi & Tích hợp toàn bộ FE–BE | Frontend | `frontend/admin.html`, `frontend/index.html` | Mới ghép tab Dashboard 3 thẻ, Câu hỏi, Đề thi ở Admin; phần còn lại tĩnh | PARTIALLY COMPLETED | Tab Part/Topic, User, Import/Export, Progress, Profile, Forgot Pass chưa tích hợp BE |
| MP-16 | Tuần 5 | Chạy test toàn hệ thống (Postman, JUnit) & Tối ưu Responsive | Testing / Frontend | `src/test/`, `GoToeic.postman_collection.json` | 36 JUnit test pass; Bootstrap grid cơ bản | NEEDS IMPROVEMENT | Postman Collection fail một số ca; chưa có JUnit cho User/Stats/Upload/Excel |
| MP-17 | Tuần 6 | Deploy thử nghiệm | Deployment | `application.properties` | Chưa có Dockerfile/script deploy/profile prod; DB pass gắn cứng máy dev | NOT IMPLEMENTED | Chưa deploy thực tế lên server/cloud |
| MP-18 | Tuần 6 | Viết báo cáo, quay video demo, nộp sản phẩm | Docs | `BaoCao_HoanThien_Nhom05.docx` | Báo cáo có sẵn nhiều chỗ tự mâu thuẫn với code | NOT IMPLEMENTED | Cần đối chiếu lại sau khi code hoàn thiện |

---

## 3. Đối chiếu chi tiết Báo cáo Tuần 1 (31/10/2026)

| ID | Thành viên | Nhiệm vụ báo cáo tuần 1 | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| W1-TH-1 | Hiếu | Lập kế hoạch, phân chia công việc, setup Github | Docs / Setup | Git repo, `README.md` | Đã setup repo GitHub (`txhiuu/gotoeic-web`) | COMPLETED | — |
| W1-TH-2 | Hiếu | Thiết kế kiến trúc tổng thể hệ thống | Docs / Arch | `backend/`, `frontend/` | Kiến trúc tách Backend Spring Boot + Frontend HTML | NEEDS IMPROVEMENT | `static/` bị tách rời khỏi `frontend/` gây chạy 2 phiên bản khác nhau |
| W1-TH-3 | Hiếu | Tổng hợp yêu cầu, xác định phạm vi và chức năng chính | Docs | `BaoCao_HoanThien_Nhom05.docx` | Có danh sách 21 UC ở báo cáo | PARTIALLY COMPLETED | Phạm vi tài liệu rộng hơn nhiều so với code hiện tại |
| W1-TH-4 | Hiếu | Khởi tạo CSDL PostgreSQL trên pgAdmin 4 | Database | `gotoeic.sql` | Script SQL chạy được và an toàn idempotent | COMPLETED | Chưa kiểm tra trực tiếp trên Postgres máy người dùng trong sandbox |
| W1-TH-5 | Hiếu | Review, duyệt biểu đồ của các thành viên | Docs | `BaoCao_HoanThien_Nhom05.docx` | Tài liệu báo cáo hoàn thiện còn giữ `<placeholder>` ở Chương 2 | NEEDS IMPROVEMENT | Còn dấu vết template chưa điền hết ở phần Khảo sát |
| W1-QA-1 | Quyền Anh | Thiết kế phác thảo giao diện Frontend (Figma) | Design | Không có link/file Figma trong repo | Không có asset thiết kế trong workspace | NOT IMPLEMENTED | Chỉ thấy giao diện HTML đã code |
| W1-QA-2 | Quyền Anh | Tìm kiếm và tổng hợp tài liệu câu hỏi TOEIC mẫu | Data | `docs/Data_TOEIC_Mau.sql`, `gotoeic.sql` | Đã biên soạn `54` câu mới đủ Part 1–7, Speaking, Writing (cùng `3` câu gốc = `57` câu trên PostgreSQL 18; `34/34 WP3_CHECK PASS`), audio `.mp3` thực tế giữ scope WP-6 | PARTIALLY COMPLETED | Đã xong bộ dữ liệu DB/SVG ở WP-3; file audio MP3 thuộc WP-6 |
| W1-MC-1 | Minh Công | Xác định các lớp đối tượng chính của hệ thống | Docs / Backend | `model/*.java` | Đã bổ sung `Part`, `Topic`, `Level` và mở rộng `User`, `Exam`, `Question`, `ExamResult`, `ExamResultDetail` (WP-3) | PARTIALLY COMPLETED | Còn `SubmitRequest.java` chưa sử dụng |
| W1-MC-2 | Minh Công | Vẽ biểu đồ lớp (Class Diagram) | Docs | `model/*.java` (có getter/setter alias snake_case) | Có hình & alias khớp Class Diagram | PARTIALLY COMPLETED | Một số phương thức mới không phản ánh trong diagram cũ |
| W1-MC-3 | Minh Công | Vẽ biểu đồ thực thể liên kết (ERD) | Docs / DB | `gotoeic.sql` vs Chương 3.4 | ERD 5 bảng không khớp SQL 8 bảng hiện tại | PARTIALLY COMPLETED | Cần cập nhật ERD theo 8 bảng thực tế |
| W1-TG-1 | Gấm | Làm khung báo cáo (Lời mở đầu, mục lục, format Word) | Docs | `BaoCao_HoanThien_Nhom05.docx` | Hoàn thành cấu trúc Word | COMPLETED | Một số tiêu đề Chương 2 còn placeholder |
| W1-TG-2 | Gấm | Viết đặc tả Use Case | Docs | `BaoCao_HoanThien_Nhom05.docx` (mục 3.2) | Có đủ 21 đặc tả Use Case chi tiết | COMPLETED | Độ chi tiết cao nhưng source code mới đáp ứng một phần nhỏ |
| W1-KH-1..3 | Huyền | Vẽ biểu đồ Use Case, Sequence Diagram (Đăng nhập, Nộp bài), Activity Diagram | Docs | `DangNhapController`, `NopBaiController` | Đã đồng bộ `HttpSession` cho `DangNhapController` và khôi phục alias `/api/nopbai/*` tại `NopBaiController` (WP-2) | COMPLETED | Khớp lại controller với Sequence Diagram |

---

## 4. Đối chiếu chi tiết Báo cáo Tuần 2 (07/11/2026)

| ID | Thành viên | Nhiệm vụ báo cáo tuần 2 | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| W2-TH-1 | Hiếu | Thiết kế CSDL PostgreSQL (script tạo bảng, dữ liệu mẫu) | Database | `gotoeic.sql` | Script 8 bảng đã có, chạy idempotent | PARTIALLY COMPLETED | Dữ liệu mẫu chỉ 2 câu hỏi; thiếu bảng `parts` & cột theo UC |
| W2-TH-2 | Hiếu | Cấu hình kết nối Database (JDBC) cho Spring Boot | Backend | `application.properties`, `application.properties.example`, `.env.example` | Đã loại bỏ mật khẩu hardcode; cấu hình hoàn toàn qua `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}` và thêm `.env.example` (WP-2) | COMPLETED | Hoàn tất ở WP-2 |
| W2-TH-3 | Hiếu | Code API Xác thực (`AuthController`, `UserDAOImpl`) | Backend | `AuthController.java`, `UserDAOImpl.java`, `DangNhapServiceImpl.java` | Hoạt động login, register, me, logout + BCrypt | COMPLETED | Thiếu profile/đổi/quên mật khẩu (được bổ sung ở pha sau) |
| W2-TH-4 | Hiếu | Viết API CRUD (Thêm, Sửa, Xóa) cho Câu hỏi | Backend | `QuestionController.java`, `QuestionDAOImpl.java` | CRUD JDBC hoạt động và trả JSON `{success, message}` thống nhất (WP-2) | PARTIALLY COMPLETED | Chưa gán nhiều `examId` & chưa chặn xóa khi đã có lượt thi (làm ở WP-3 & WP-6) |
| W2-TH-5 | Hiếu | Quản lý Git, xử lý conflict, review code | Infra | Git history (`main`) | Có lịch sử merge các nhánh rõ ràng | COMPLETED | Nhưng thiếu bước đồng bộ `frontend/` vào `static/` |
| W2-QA-1 | Quyền Anh | Thiết kế UI/UX (Mockup) cho trang chủ và Admin | Frontend | `frontend/*.html`, `static/*.html` | Giao diện trực quan Bootstrap 5 hoàn chỉnh về mặt thị giác | COMPLETED | — |
| W2-QA-2 | Quyền Anh | Code giao diện trang chủ (`index.html`) bằng Bootstrap | Frontend | `frontend/index.html` | Đã code đầy đủ section, modal, bảng | PARTIALLY COMPLETED | Bản `static/index.html` cũ chưa xóa/cập nhật |
| W2-QA-3 | Quyền Anh | Code giao diện Quản trị (`admin.html`) gồm Sidebar và Dashboard | Frontend | `frontend/admin.html` | Sidebar 7 nút, các view chuyển tab tốt | PARTIALLY COMPLETED | Tab Part/Topic, User, Import/Export, Dashboard phổ điểm vẫn tĩnh |
| W2-QA-4 | Quyền Anh | Viết JS Validation form Đăng nhập/Đăng ký | Frontend | `frontend/index.html` (`handleLogin`, `handleRegister`) | Có validate regex email, họ tên tiếng Việt, độ dài >= 6 | NEEDS IMPROVEMENT | Lệch quy định 8 ký tự trong UC; không đồng bộ `regConfirm` trực tiếp khi gõ |
| W2-QA-5 | Quyền Anh | Gọi API Auth từ Frontend để kết nối Backend | Frontend | `frontend/index.html`, `frontend/admin.html` | Login/Logout gọi `/api/auth/*` có `credentials: 'include'` | BROKEN | `handleRegister()` gọi `resp.json()` 2 lần khi lỗi; `restoreSession()` không được gọi lúc khởi tạo trang chủ |
| W2-MC-1 | Minh Công | Vẽ Class Diagram và ERD tổng thể dự án | Docs | Tài liệu `.docx` | Đã có hình minh họa | PARTIALLY COMPLETED | Lệch ERD 5 bảng vs SQL 8 bảng |
| W2-MC-2 | Minh Công | Cấu hình dependency (JDBC, PostgreSQL) trong `pom.xml` | Backend | `backend/pom.xml` | Có `spring-boot-starter-data-jdbc`, `postgresql`, `h2` | COMPLETED | — |
| W2-MC-3 | Minh Công | Code API lấy danh sách (GET) và chi tiết câu hỏi | Backend | `QuestionController.java`, `AdminContentController.java`, `QuestionDAOImpl.java` | Đã ẩn `correctAnswer`/`explanation` cho Guest/Student (WP-2) & hỗ trợ lọc `?part=&topicId=&levelId=` (WP-3) | PARTIALLY COMPLETED | Phân trang theo Part/Topic/Level làm ở WP-6 |
| W2-MC-4 | Minh Công | Hỗ trợ sửa các lỗi kết nối CSDL | Backend | `ExamResultDAOImpl`, `QuestionDAOImpl` | KeyHolder `RETURN_GENERATED_KEYS` tương thích H2 & PostgreSQL | COMPLETED | Đã sửa ở commit `9ee7372` |
| W2-MC-5 | Minh Công | Kiểm thử các API cơ bản bằng Postman | Testing | `docs/GoToeic.postman_collection.json` | Đã có collection cho Auth, Exam, Questions, History | PARTIALLY COMPLETED | Collection có request sai đường dẫn / sai rule hiện tại |
| W2-TG-1 | Gấm | Chèn hình ảnh (Mockup, biểu đồ) vào Báo cáo Word | Docs | `BaoCao_HoanThien_Nhom05.docx` | Đã chèn hình trong `.docx` | COMPLETED | — |
| W2-TG-2 | Gấm | Viết nội dung chi tiết các chương trong báo cáo BTL | Docs | `BaoCao_HoanThien_Nhom05.docx` | Có Chương 1–4 đầy đủ hơn | PARTIALLY COMPLETED | Khẳng định nhiều chức năng/test không tồn tại trong source |
| W2-TG-3 | Gấm | Kiểm thử giao diện Admin (form Thêm câu hỏi, Validation) | Testing / FE | `frontend/admin.html` | Form Thêm/Sửa câu hỏi hoạt động với trắc nghiệm chuẩn | PARTIALLY COMPLETED | Lỗi `editQuestion()` cho Speaking/Writing; thiếu ô audio/image/topic/level |
| W2-TG-4 | Gấm | Rà soát lỗi chính tả, format văn bản | Docs | `.docx` | Đã format báo cáo | COMPLETED | Còn placeholder Chương 2 |
| W2-TG-5 | Gấm | Tổng hợp nội dung & thiết kế Slide thuyết trình | Docs | Không có file slide trong repo | Không tìm thấy file `.pptx` trong workspace | NOT IMPLEMENTED | Cần lưu giữ ngoài/chưa đưa vào repo |
| W2-KH-1..2 | Huyền | Viết 2 JUnit test (`testLoginSuccess`, `testLoginFail`) & chạy `mvnw test` | Testing | `LoginTest.java` | Có 2 test case chạy pass trên MockMvc | COMPLETED | Đã mở rộng thành 10 class / 36 test |
| W2-KH-3..5 | Huyền | Tài liệu Swagger/Postman, test API nộp bài & luồng tổng thể | Testing / Docs | `SwaggerDocTest.java`, `docs/` | Có `OpenApiConfig`, `openapi.json`, `NopBaiApiTest`, `LuongNghiepVuTest` | PARTIALLY COMPLETED | `openapi.json` & `KIEM_THU.md` bị cũ so với code mới |

---

## 5. Đối chiếu chi tiết Báo cáo Tuần 3 (14/11/2026)

| ID | Thành viên | Nhiệm vụ báo cáo tuần 3 | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| W3-TH-1 | Hiếu | Viết API Nộp bài (`POST /api/exam/submit`) | Backend | `NopBaiController.java` | Có `/api/exam/*` & alias `/api/nopbai/*`, check session/userId, hỗ trợ `autoSubmit: true` & chống trùng `submissionId` (WP-2) | PARTIALLY COMPLETED | Thiếu lưu Speaking/Writing text/audio & server clock (WP-5) |
| W3-TH-2 | Hiếu | Viết logic chấm điểm tự động (so sánh đáp án) | Backend | `NopBaiServiceImpl.java` | So sánh `selected` với `correctAnswer`, tính `score` (10) & `scoreToeic` (990) | COMPLETED | Công thức `scoreToeic = ratio * 990` chuẩn hóa hơn bản cũ, nhưng FE Lịch sử chưa theo |
| W3-TH-3 | Hiếu | Cập nhật script SQL (tạo bảng `exam_result_details`) & cấu hình DB | Database | `gotoeic.sql`, `schema.sql` | Đã nâng lên bảng `user_exam_details` và lưu mỗi câu khi nộp bài | PARTIALLY COMPLETED | Có ghi vào DB khi nộp bài nhưng **không có hàm/API nào đọc lại** |
| W3-QA-1 | Quyền Anh | Code UI Phòng thi (hiển thị câu hỏi, Next/Prev) | Frontend | `frontend/index.html` | Hiển thị toàn bộ danh sách câu hỏi + Palette nhảy câu | NEEDS IMPROVEMENT | Không có nút chuyển từng câu `Next`/`Prev` như mô tả |
| W3-QA-2 | Quyền Anh | Code JS đồng hồ đếm ngược | Frontend | `frontend/index.html` (`startExam`, `updateTimerDisplay`) | Có đếm ngược client và cảnh báo hết giờ | PARTIALLY COMPLETED | Không đồng bộ thời gian bắt đầu từ server (UC 3.2.8); auto-submit lỗi `400` nếu chưa chọn câu nào |
| W3-QA-3 | Quyền Anh | Gọi API lấy đề thi và API Nộp bài (`fetch`) | Frontend | `frontend/index.html` | `startExam()` gọi `/api/exams/{id}`, `confirmSubmitExam()` gọi `/api/exam/submit` | BROKEN | Màn hình chọn đề ở trang chủ **không tự gọi `loadExamsFromApi()`** nên user không bấm vào `startExam()` được nếu không gõ filter |
| W3-QA-4 | Quyền Anh | Hiển thị màn hình Kết quả thi | Frontend | `frontend/index.html` (`resultSection`) | Hiện điểm 10, điểm TOEIC, số câu đúng, thời gian, xem lại lời giải | PARTIALLY COMPLETED | Thiếu thống kê theo Part và bộ lọc câu Sai/Trống/Đánh dấu |
| W3-MC-1..2 | Minh Công | Viết API lấy danh sách đề (`GET /api/exams`) & chi tiết đề kèm câu hỏi | Backend | `ExamController.java`, `QuestionDAOImpl.java` | Trả mảng đề + `X-Total-Count` và chi tiết `questions` không kèm `correctAnswer` | COMPLETED | Đáp ứng cơ bản; thiếu lọc `is_public` & chi tiết đáp án cho Admin |
| W3-MC-3 | Minh Công | Test API bằng Postman, đảm bảo cấu trúc JSON | Testing | `docs/GoToeic.postman_collection.json` | Có file Postman collection | PARTIALLY COMPLETED | Collection còn nhiều test cũ |
| W3-TG-1..2 | Gấm | Code UI Quản lý đề thi (Thêm/Sửa/Xóa) & gọi API của Công | Frontend | `frontend/admin.html` (`viewExam`) | Thêm, Sửa, Xóa, Xem chi tiết, Phân trang đề thi gọi API `/api/exams` hoạt động | BROKEN | Xem chi tiết `viewExam()` không hiện được đáp án đúng vì API ẩn `correctAnswer`; không gán được câu hỏi lúc tạo/sửa đề; `static/admin.html` là bản mockup cũ |
| W3-TG-3 | Gấm | Cập nhật đặc tả UC "Làm bài thi" & "Quản lý đề thi" | Docs | `BaoCao_HoanThien_Nhom05.docx` | Đã có chi tiết trong báo cáo | COMPLETED | — |
| W3-KH-1 | Huyền | Viết API lưu lịch sử làm bài (`GET/POST /api/history`) | Backend | `ExamResultController.java`, `ExamResultDAOImpl.java` | Hoạt động với kiểm tra session, `400/403/404` | PARTIALLY COMPLETED | Thiếu lọc theo loại bài, phân trang và chi tiết từng câu |
| W3-KH-2..3 | Huyền | Viết 2 JUnit test API Đề thi/Nộp bài & Postman Nộp bài | Testing / Docs | `BackendTest.java`, `NopBaiApiTest.java`, Postman | Có tới 10 test trong `BackendTest` + 3 test `NopBaiApiTest` pass | NEEDS IMPROVEMENT | Postman collection test `Nop bai trang` bị lệch |

---

## 6. Đối chiếu chi tiết Báo cáo Tuần 4 (21/11/2026)

| ID | Thành viên | Nhiệm vụ báo cáo tuần 4 | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| W4-TH-1 | Hiếu | Hỗ trợ ghép API vào giao diện & xử lý lỗi CORS | Backend / FE | `WebConfig.java`, `AdminInterceptor.java`, HTML | Đã cấu hình CORS `allowedOriginPatterns("*")`, `allowCredentials(true)`, cho qua `OPTIONS` | COMPLETED | Cần siết lại danh sách origin thay vì `"*"` khi deploy |
| W4-TH-2 | Hiếu | Review code FE–BE sau khi ghép nối | Quality | Commit `fbbaaa3`, `9ee7372` | Đã sửa nhiều lỗi cơ bản ở backend | NEEDS IMPROVEMENT | Bỏ sót lỗi ở `frontend/index.html` (chưa init, lỗi register), `admin.html` (`editQuestion`), và quên sync `static/` |
| W4-TH-3 | Hiếu | Cấu hình DB & chuẩn bị môi trường deploy thử nghiệm | Deployment | `application.properties.example` | Chưa có Dockerfile / config deploy cloud | NOT IMPLEMENTED | Chưa có kịch bản/môi trường deploy thực thụ |
| W4-TH-4 | Hiếu | Viết kịch bản Demo, báo cáo BTL, merge Git | Docs | Báo cáo Word, Git | Đã merge trên GitHub | PARTIALLY COMPLETED | Không có file script demo trong repo |
| W4-QA-1 | Quyền Anh | Ghép `GET /api/exams` vào trang danh sách đề thi | Frontend | `frontend/index.html` (`loadExamsFromApi`) | Hàm đã viết nhưng **quên gọi lúc khởi tạo** | BROKEN | Phải gõ ô tìm kiếm bảng mới tải dữ liệu |
| W4-QA-2 | Quyền Anh | Ghép `GET /api/exams/{id}` & `POST /api/exam/submit` vào Phòng thi | Frontend | `frontend/index.html` | Hoạt động với câu trắc nghiệm thường khi đã đăng nhập | PARTIALLY COMPLETED | Hỏng với câu Speaking/Writing (gửi bừa `'A'`) & câu Listening audio/image |
| W4-QA-3 | Quyền Anh | Xử lý trạng thái (Loading, báo lỗi) khi gọi API | Frontend | `frontend/index.html` (`showToast`, spinner) | Có spinner tải đề/lịch sử và Toast báo lỗi | BROKEN | `handleRegister()` lỗi đọc body `resp.json()` hai lần gây hiển thị sai lỗi mất kết nối |
| W4-QA-4 | Quyền Anh | Ghép `GET /api/history` vào trang cá nhân Sinh viên | Frontend | `frontend/index.html` (`openHistoryModal`) | Tải lịch sử thật theo `currentUser.id` & `credentials: 'include'` | PARTIALLY COMPLETED | Sai công thức điểm TOEIC (dòng 1782); nút "Làm lại" gắn cứng `120` phút; không có xem chi tiết câu sai |
| W4-QA-5 | Quyền Anh | Tối ưu UI/UX luồng làm bài thi (Responsive) | Frontend | `frontend/index.html` CSS | Có responsive navbar & split-screen media query `@media (min-width: 992px)` | NEEDS IMPROVEMENT | Mobile thiếu nút chuyển nhanh / sticky bottom; split-screen không kích hoạt vì thiếu type |
| W4-MC-1 | Minh Công | Viết API Thống kê Dashboard (`countUsers`, `countQuestions`, `countExams`) | Backend | `ThongKeController.java`, `ThongKeDAOImpl.java` | Trả về đúng 3 con số đếm qua `GET /api/admin/statistics` | COMPLETED | Còn quá tối giản so với Dashboard UI |
| W4-MC-2 | Minh Công | Hoàn thiện API CRUD Đề thi | Backend | `ExamController.java`, `ExamDAOImpl.java` | CRUD + search + paginate + skillFilter hoạt động | COMPLETED | Chưa gán danh sách câu hỏi trực tiếp trong API Đề thi |
| W4-MC-3 | Minh Công | Viết thêm 2 JUnit test cho API mới (`TC_STATS_01`, `TC_STATS_02`, phân trang) | Testing | `BackendTest.java`, `AdminCrudTest.java` | Có test stats, phân trang và Admin CRUD pass 100% | COMPLETED | — |
| W4-MC-4..5 | Minh Công | Hỗ trợ test E2E và sửa bug Backend phát sinh | Backend / Test | `NopBaiServiceImpl`, `QuestionController`, `AdminContentController`, `Wp2SecurityAndExamTest` | Đã vá toàn bộ lộ đáp án ở `/api/exam/info/{id}` & `/api/questions*`, bổ sung `/api/admin/**` và pass `Wp2SecurityAndExamTest` (WP-2) | COMPLETED | Hoàn tất ở WP-2 |
| W4-TG-1 | Gấm | Ghép API CRUD Câu hỏi/Đề thi vào `admin.html` | Frontend | `frontend/admin.html` | Thêm/Sửa/Xóa câu hỏi & đề thi gọi backend thành công với session ADMIN | BROKEN | Lỗi sửa câu S/W bị đổi về Part 5; `viewExam` không hiện đáp án đúng; `static/admin.html` vẫn giả |
| W4-TG-2 | Gấm | Ghép API Thống kê lên Dashboard Admin | Frontend | `frontend/admin.html` (`loadDashboard`) | 3 thẻ KPI, thanh phân bố Part và số câu theo đề lấy dữ liệu thật | PARTIALLY COMPLETED | Khối Phổ điểm (0%) & Lịch sử nộp bài vẫn là HTML tĩnh cứng |
| W4-TG-3..4 | Gấm | Cập nhật báo cáo BTL Chương Tích hợp & Kiểm thử, soát chính tả | Docs | `BaoCao_HoanThien_Nhom05.docx` | Có Chương 4 | PARTIALLY COMPLETED | Chép cả các test API không tồn tại vào báo cáo |
| W4-KH-1..5 | Huyền | Chạy Postman E2E, viết báo cáo kiểm thử, cập nhật `docs/openapi.json` | Testing / Docs | `docs/KIEM_THU.md`, `docs/openapi.json`, `docs/GoToeic.postman_collection.json` | Cả 3 tài liệu đã tồn tại nhưng đều lạc hậu sau các commit `fbbaaa3` và `9ee7372` | PARTIALLY COMPLETED | Cần viết lại cho khớp API thực |

---

## 7. Đối chiếu chi tiết Báo cáo Tuần 5 (28/11/2026)

| ID | Thành viên | Nhiệm vụ báo cáo tuần 5 | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| W5-TH-1 | Hiếu | Viết API Thống kê chi tiết: Điểm TB của User, tỷ lệ đúng/sai theo Part | Backend | *Chưa có* (thiếu trong `ThongKeController` / `StatsController`) | `ThongKeController` chỉ đếm tổng 3 bảng; **không có API `/api/stats` hay `/api/stats/users/{id}`** | NOT IMPLEMENTED | Báo cáo hoàn thiện cũng ghi đã test nhưng code hoàn toàn không có |
| W5-TH-2 | Hiếu | Viết API Bảng xếp hạng (Leaderboard) lấy Top 10 User | Backend | *Chưa có* | Không có controller, DAO hay câu SQL nào xếp hạng người dùng | NOT IMPLEMENTED | Chưa làm cả BE lẫn FE |
| W5-TH-3 | Hiếu | Hỗ trợ Quyền Anh ghép API Thống kê (Chart.js) | FE / BE | `frontend/index.html` | Không có Chart.js trong HTML | NOT IMPLEMENTED | — |
| W5-QA-1 | Quyền Anh | Nâng cấp UI Phòng thi 4 kỹ năng (`<audio controls>`, Speaking ghi âm, Writing đếm từ) | Frontend | `AudioExamPlayer.jsx`, `StimulusCard.jsx`, `SpeakingTaskPanel.jsx`, `WritingTaskPanel.jsx`, `ExamRoomPage.jsx` | Có audio player khóa phát ở Full Test / tua tự do ở Practice, `MediaRecorder` thu âm & upload `/api/exam/speaking/upload-recording`, Writing đếm từ + lưu nháp DB | COMPLETED | Hoàn tất cùng Mock Test 01 (chưa tích hợp Leaderboard/Stats) |
| W5-QA-2 | Quyền Anh | Làm Trang Thống kê Cá nhân: Dùng Chart.js vẽ biểu đồ tròn/cột | Frontend | `frontend/src/pages/ProgressPage.jsx` | Trang tiến độ đang chờ API thống kê cá nhân WP-5 | NOT IMPLEMENTED | Phần còn lại của WP-5 |
| W5-QA-3 | Quyền Anh | Làm Trang Bảng Xếp Hạng (Leaderboard) | Frontend | — | Chưa tạo trang Leaderboard | NOT IMPLEMENTED | Phần còn lại của WP-5 |
| W5-MC-1 | Minh Công | Cập nhật DB: Thêm cột `audio_url`, `image_url` & hỗ trợ 4 kỹ năng vào bảng `questions` | Database / BE | `gotoeic.sql`, `schema.sql`, `Question.java`, `QuestionDAOImpl.java`, `StimulusDAO*`, `MediaAssetDAO*` | Đã hỗ trợ đầy đủ 4 kỹ năng + Stimuli + MediaAssets + Speaking/Writing submissions + Drafts trên PostgreSQL & Backend | COMPLETED | Hoàn tất cho học viên; phần Admin Upload UI thuộc WP-6 |
| W5-MC-2 | Minh Công | Viết API Quản lý User cho Admin (Danh sách, Khóa/Mở khóa) | Backend | `UserDAO.java`, `WebConfig.java` | Mới có method `findAll`/`update` trong `UserDAO` và path `/api/users/**` trong `AdminInterceptor`; **chưa có `UserController`** | PARTIALLY COMPLETED | Thiếu toàn bộ REST endpoints quản lý user |
| W5-MC-3 | Minh Công | Chạy thử script SQL mới để nạp 50+ câu hỏi vào DB | Database | `docs/Data_TOEIC_Mau.sql`, `gotoeic.sql`, `scripts/wp3_remediate_postgres.sql`, `scripts/wp3_post_verify_postgres.sql`, `scripts/run_wp3_postgres_migration.ps1` | Đã chạy thực tế trên PostgreSQL 18 và xác nhận **34/34 `WP3_CHECK PASS`** (`57` câu = `54` dataset + `3` gốc, `3` đề, `57` liên kết, không orphan FK/trùng lặp). Sửa lỗi assertion `dataset_questions_count = 44` bằng truy vấn quan hệ READ-ONLY (không sửa dữ liệu DB) | COMPLETED | Nghiệm thu WP-3 thành công |
| W5-MC-4 | Minh Công | Viết 2 JUnit test cho API Thống kê chi tiết và Quản lý User | Testing | `BackendTest.java` | Chỉ test `countUsers/Questions/Exams` ở `BackendTest`; chưa có test thống kê chi tiết hay User management | NOT IMPLEMENTED | — |
| W5-TG-1a | Gấm | Nâng cấp Admin: Dùng Chart.js vẽ biểu đồ (lượt thi, phổ điểm) | Frontend | `frontend/admin.html` | Không có Chart.js; chỉ có thanh `.progress-bar` cho số câu Part 1–7, còn biểu đồ Phổ điểm hiện toàn `0 SV (0%)` | NOT IMPLEMENTED | Chưa tích hợp Chart.js và API phổ điểm |
| W5-TG-1b | Gấm | Thêm UI Quản lý User | Frontend | `frontend/admin.html` (`viewUser`, `#userModal`) | Bảng User chỉ có 2 dòng HTML tĩnh; `#userModal` ghi *"Tính năng Thêm user đang phát triển..."* | NOT IMPLEMENTED | Hoàn toàn tĩnh |
| W5-TG-1c | Gấm | Sửa form Thêm câu hỏi có ô nhập Link Audio/Ảnh | Frontend | `frontend/admin.html` (`questionModal`) | Form không có trường nhập `audioUrl` hay `imageUrl` | NOT IMPLEMENTED | Chỉ có ô nhập text S/W và 4 lựa chọn A–D |
| W5-TG-2 | Gấm | Hoàn thiện 100% Báo cáo BTL cuối kỳ | Docs | `BaoCao_HoanThien_Nhom05.docx` | Báo cáo hoàn thiện đã tổng hợp | PARTIALLY COMPLETED | Ghi sai lệch trạng thái thực tế của tuần 5 |
| W5-KH-1..3 | Huyền | Tạo `Data_TOEIC_Mau.sql` (50–100 câu), cập nhật Postman Collection API mới & Test E2E | Data / Testing | `docs/Data_TOEIC_Mau.sql`, `docs/GoToeic.postman_collection.json` | Đã nghiệm thu `docs/Data_TOEIC_Mau.sql` trên PostgreSQL 18 (`54` câu mới + backfill Q1–Q3 + 5 ảnh SVG thật, `34/34 WP3_CHECK PASS`) | PARTIALLY COMPLETED | Phần Dataset SQL đã `DONE` ở WP-3; còn cập nhật Postman Collection ở WP-8 |

---

## 8. Đối chiếu chi tiết Báo cáo Tuần 6 (05/12/2026)

| ID | Thành viên | Nhiệm vụ báo cáo tuần 6 | Nhóm | File / Module liên quan | Thực trạng thực tế | Trạng thái | Ghi chú thiếu sót / Lỗi |
|---|---|---|---|---|---|---|---|
| W6-TH-1 | Hiếu | Rà soát toàn bộ Source Code (BE + FE) lần cuối | Quality | Toàn repo | Chưa đồng bộ `frontend/` với `static/`; còn lỗi runtime rõ rệt trên FE | BROKEN | Cần rà soát lại sau khi sửa và hoàn thiện |
| W6-TH-2 | Hiếu | Hỗ trợ kỹ thuật deploy thử nghiệm lên server/cloud | Deployment | — | Chưa có cấu hình deploy, biến môi trường hay hướng dẫn cloud | NOT IMPLEMENTED | — |
| W6-TH-3 | Hiếu | Viết kịch bản Live Demo và Q&A | Docs | — | Chưa có tài liệu kịch bản demo trong repo | NOT IMPLEMENTED | — |
| W6-TH-4 | Hiếu | Đóng gói toàn bộ hồ sơ nộp bài | Docs | Repo gốc | Đã có source, `gotoeic.sql`, báo cáo `.docx` | PARTIALLY COMPLETED | Thiếu slide, video, bản fix hoàn chỉnh |
| W6-QA-1 | Quyền Anh | Kiểm tra & sửa lỗi giao diện UI/UX còn tồn đọng | Frontend | `frontend/index.html` | Còn lỗi treo bảng đề, lỗi register 2 lần đọc JSON, sai điểm TOEIC lịch sử | PARTIALLY COMPLETED | Chưa hoàn tất sửa lỗi UI |
| W6-QA-2 | Quyền Anh | Test Responsive trên Mobile, Tablet, PC | Frontend / Test | `frontend/*.html` | Dùng Bootstrap responsive cơ bản; sidebar admin `260px` cố định không thu gọn được trên mobile! | NEEDS IMPROVEMENT | **Admin `sidebar` (`admin.html` dòng 22) cố định `width: 260px` không có offcanvas/collapse trên màn hình hẹp** |
| W6-QA-3..4 | Quyền Anh | Hỗ trợ quay Demo & kiểm tra luồng tích hợp thực tế | Testing | — | Luồng FE hiện tại chưa trơn tru khi chạy thực | PARTIALLY COMPLETED | — |
| W6-MC-1 | Minh Công | Sửa bug Backend phát sinh trong quá trình test E2E | Backend | `backend/` | Đã sửa hoàn toàn lộ đáp án, brute-force `429` DB-backed, session `DangNhapController`, alias `/api/nopbai/*`, `autoSubmit` (WP-2) | COMPLETED | Hoàn tất các bug Backend hiện tại ở WP-2 |
| W6-MC-2 | Minh Công | Export file Database `.sql` phiên bản cuối cùng | Database | `gotoeic.sql` | File `gotoeic.sql` có DDL `10` bảng + bảng `login_attempts` (WP-2) + nhận diện cả đề `Full Test 01` có dấu/không dấu và `ON CONFLICT (exam_id, question_id) DO NOTHING` | COMPLETED | Đã đồng bộ schema 4 kỹ năng & chống trùng lặp seed trên PostgreSQL |
| W6-MC-3 | Minh Công | Đảm bảo Server Backend ổn định, CORS an toàn trước demo | Backend | `WebConfig.java`, `application.properties`, các Controller | Đã siết CORS theo `${APP_CORS_ALLOWED_ORIGINS}`, bỏ wildcard `*` ở Controller và đưa DB password ra biến môi trường `${DB_PASSWORD}` (WP-2) | COMPLETED | Hoàn tất ở WP-2 |
| W6-MC-4 | Minh Công | Review tài liệu API (Swagger) | Docs | `docs/openapi.json`, `OpenApiConfig.java` | `docs/openapi.json` lệch nhiều endpoint thực tế | PARTIALLY COMPLETED | Chưa đồng bộ lại `openapi.json` |
| W6-TG-1..3 | Gấm | Hoàn thiện Báo cáo Word, Slide PowerPoint, soát lỗi chính tả | Docs | `BaoCao_HoanThien_Nhom05.docx` | File Word có sẵn; chưa có `.pptx` trong workspace | NOT IMPLEMENTED | Slide chưa kiểm chứng/chưa có trong repo |
| W6-KH-1..4 | Huyền | Quay Video Demo, viết User Guide sinh viên, test E2E cuối cùng | Testing / Docs | `docs/KIEM_THU.md`, `README.md` | Không có User Guide riêng & video trong repo; `KIEM_THU.md` bị lỗi thời | NOT IMPLEMENTED | Cần chạy E2E lại sau khi hoàn thiện |

---

## 9. Đối chiếu 21 Use Cases & Bảng Lỗi trong Báo cáo Hoàn thiện

### 9.1. Ma trận 21 Use Cases (Mục 3.2)

| UC ID | Tên Use Case | File / Module liên quan | Thực trạng thực tế | Trạng thái | Khoảng trống chính |
|---|---|---|---|---|---|
| UC-01 | Đăng nhập | `AuthController`, `DangNhapController`, `DangNhapServiceImpl`, `LoginAttemptServiceImpl`, React `AuthPage` | Hoạt động đầy đủ cả `/api/auth/login` & `/api/dangnhap/kiemTraDangNhap`, tạo `HttpSession`, khóa 5 phút HTTP `429` sau 3 lần sai (bảng `login_attempts`) | COMPLETED | Hoàn tất ở WP-2 |
| UC-02 | Xem giới thiệu và hướng dẫn sử dụng | `frontend/index.html` (`#top`, `#huongdan`) | Hiển thị mục tiêu, 4 kỹ năng, 3 bước học, CTA | COMPLETED | — |
| UC-03 | Xem danh sách chủ đề, Part TOEIC và đề thi công khai | `ExamController`, `frontend/index.html` | `SKILLS` hiển thị tĩnh; `loadExamsFromApi()` không được gọi lúc mở trang | BROKEN | Chưa tự tải đề lúc mở trang; thiếu API Topics/Parts, thiếu lọc `is_public` |
| UC-04 | Đăng ký tài khoản | `AuthController`, `DangNhapServiceImpl`, React `AuthPage` | Đã sửa JSON stream & đồng bộ quy tắc mật khẩu `>= 8` ký tự + email duy nhất trên cả BE & React (WP-1, WP-4) | COMPLETED | Hoàn tất ở WP-4 |
| UC-05 | Quên mật khẩu và đặt lại mật khẩu | `AuthController`, `DangNhapServiceImpl`, `UserDAOImpl`, `PasswordResetDeliveryService`, `CsrfInterceptor`, `AuthPage`, `ResetPasswordPage` | Đã tích hợp `spring-boot-starter-mail` (`JavaMailSender`) gửi HTML+text fallback (`WP-4B`), SHA-256 token 15 phút dùng 1 lần, rate-limit `429`, không ghi token/email/mật khẩu ra log, khóa `demoResetUrl` khỏi production, chống dò tìm email cả khi SMTP lỗi (`503`), startup guard production và CSRF (`WP-4A`); giao diện đầy đủ tại `/forgot-password` & `/reset-password` | PARTIALLY COMPLETED | Đã xong code & mock SMTP (`70/70` JUnit PASS); giữ `WP-4 IN PROGRESS` chờ bạn test gửi nhận mail SMTP thực tế trên Windows 11 |
| UC-06 | Tìm kiếm và lọc câu hỏi, chủ đề hoặc đề thi | `ExamController`, `PracticeController`, React `HomePage`/`ExamRoomPage` | Hỗ trợ tìm kiếm đề, lọc kỹ năng, `GET /api/categories/public` và `POST /api/practice/start` theo Part/Topic/Level | COMPLETED | Phần lọc nâng cao trong Admin Ngân hàng câu hỏi giữ cho WP-6 |
| UC-07 | Luyện tập theo Part hoặc chủ đề | `PracticeController`, React `ExamRoomPage` (Practice Configurator) | Cho chọn đa Part, Topic, Level, giới hạn câu & tùy chỉnh đếm giờ, mở khóa tua lại audio | COMPLETED | Hoàn tất cùng Mock Test 01 |
| UC-08 | Làm đề thi thử | `ExamController`, `SpeakingWritingController`, React `ExamRoomPage` | Intro chọn 4 kỹ năng tách biệt (45m L / 75m R / 20m S / 60m W), đồng bộ Draft DB/localStorage, khóa nghe lại Listening Full Test, che chữ Part 1–2, `MediaRecorder` Speaking & đếm từ Writing | COMPLETED | Timer chạy client kèm đồng bộ `remaining_seconds` trong `exam_drafts` |
| UC-09 | Nộp bài và xem kết quả | `NopBaiController`, `NopBaiServiceImpl`, React `ExamResultPage` | Chấm L&R (thang 10, 495, 990), lưu `is_correct = NULL` chờ tự đánh giá cho Speaking/Writing, thống kê từng Part & ConfirmModal breakdown | COMPLETED | Hoàn tất |
| UC-10 | Xem đáp án và lời giải chi tiết | `NopBaiServiceImpl`, `ExamResultController`, React `ExamResultPage` | Xem lại được cả ngay sau nộp lẫn từ Lịch sử (`/api/history/{id}/details`), lọc `Tất cả / Sai / Trống / Cờ` + Part, hiển thị lý do loại A–D, từ vựng, ngữ pháp, bẫy, transcript EN/VI & rubric | COMPLETED | Hoàn tất |
| UC-11 | Xem lịch sử làm bài | `ExamResultController`, React `HistoryPage` | Tải từ `/api/history`, lọc theo `examType` (`MOCK`/`PRACTICE`) & `skill`, nút `"Xem chi tiết"` mở `/result?resultId=...` & `"Làm lại"` | COMPLETED | Hoàn tất |
| UC-12 | Theo dõi tiến độ học tập | `frontend/index.html` (`progressModal`) | Modal chỉ hiển thị số liệu tĩnh giả lập | NOT IMPLEMENTED | Thiếu API tiến độ (7 ngày / 30 ngày / tất cả), điểm cao nhất/TB, tỷ lệ đúng từng Part, Part yếu nhất |
| UC-13 | Xem và cập nhật hồ sơ cá nhân | `AuthController` (`/profile`), `DangNhapServiceImpl`, `UserDAOImpl`, React `ProfilePage` | Hiển thị `fullName`, `email`, `role`, `createdAt`, cập nhật `fullName` lưu DB, khóa `email` (WP-4) | COMPLETED | Hoàn tất ở WP-4 |
| UC-14 | Đổi mật khẩu | `AuthController` (`/change-password`), `DangNhapServiceImpl`, `UserDAOImpl`, React `ProfilePage` | Kiểm tra `currentPassword` (BCrypt), bắt buộc `>= 8` ký tự, cấm trùng MK cũ, xoay `sessionId` (WP-4) | COMPLETED | Hoàn tất ở WP-4 |
| UC-15 | Đăng xuất | `AuthController`, `PublicLayout`, `AdminLayout`, `ConfirmModal` | Hủy session phía server kèm hộp thoại xác nhận `"Bạn có chắc chắn muốn đăng xuất?"` cho cả Student & Admin (WP-4) | COMPLETED | Hoàn tất ở WP-4 |
| UC-16 | Quản lý tài khoản và phân quyền người dùng | `UserDAO`, `AdminInterceptor`, `frontend/admin.html` (`viewUser`) | Chỉ có DAO & path interceptor; UI admin tĩnh hoàn toàn (`#userModal` stub) | NOT IMPLEMENTED | Thiếu `UserController`, tìm kiếm, thêm/sửa vai trò, khóa/mở khóa (chặn tự khóa chính mình) |
| UC-17 | Quản lý Part TOEIC, chủ đề và mức độ câu hỏi | `parts`, `topics`, `levels`, `PartDAO`, `TopicDAO`, `LevelDAO`, React `AdminPendingModulePage` | Đã bổ sung bảng `parts`, seed danh mục mẫu (9 Part, 8 Topic, 4 Level) & DAO ở WP-3 | PARTIALLY COMPLETED | Thiếu Controller CRUD và React UI (`/admin/categories`) ở WP-6 |
| UC-18 | Tạo và quản lý đề thi thử | `ExamController`, React `AdminExamsPage` | CRUD đề + xem chi tiết đáp án Admin + khóa xóa đề đã có kết quả `409` & FK `RESTRICT` (WP-3) | PARTIALLY COMPLETED | Thiếu UI chọn câu hỏi vào đề theo Part & cảnh báo đủ 200 câu (WP-6) |
| UC-19 | Quản lý ngân hàng câu hỏi | `QuestionController`, `QuestionDAOImpl`, React `AdminQuestionsPage` | CRUD câu hỏi + lọc `part`/`topicId`/`levelId` + hỗ trợ Part 2 (3 đáp án), S/W & khóa xóa `409` (WP-3) | PARTIALLY COMPLETED | Thiếu phân trang & Upload `.mp3`/`.jpg`/`.png` (WP-6) |
| UC-20 | Nhập và xuất dữ liệu câu hỏi | `frontend/admin.html` (`viewImp`) | Giao diện dropzone + nút không có sự kiện `onclick`; backend không có Apache POI | NOT IMPLEMENTED | Thiếu tải file mẫu `.xlsx`, import tối đa 1000 dòng kèm báo lỗi từng dòng, xuất `.xlsx` theo bộ lọc |
| UC-21 | Xem bảng điều khiển, thống kê và báo cáo | `ThongKeController`, `frontend/admin.html` (`viewDash`) | Đếm 3 KPI thật + phân bố Part & số câu theo đề | PARTIALLY COMPLETED | Phổ điểm & lịch sử nộp gần đây là HTML giả; thiếu lọc khoảng thời gian, biểu đồ theo ngày/đề/Part và xuất báo cáo Excel |

### 9.2. Đối chiếu trạng thái Bảng Lỗi #1–#18 trong Báo cáo Hoàn thiện

| Bug # | Mô tả trong Báo cáo | Báo cáo ghi | Thực tế kiểm chứng trong Code |
|---:|---|---|---|
| 1 | Mật khẩu `"123456"` đăng nhập mọi tài khoản | Đã sửa | **ĐÃ SỬA** (`DangNhapServiceImpl.java` bỏ điều kiện `||`, có `LoginTest.testLoginFail`) |
| 2 | Response đăng nhập lộ trường `password` | Đã sửa | **ĐÃ SỬA** (`@JsonIgnore` trên `User.getPassword()`, `LoginTest` đã assert) |
| 3 | Lỗi CORS, OPTIONS preflight bị chặn, thiếu `credentials` | Đã sửa | **ĐÃ SỬA** (`WebConfig`, `AdminInterceptor` cho qua `OPTIONS`, `frontend/*.html` có `credentials: 'include'`, nhưng `static/*.html` vẫn thiếu) |
| 4 | Phân quyền API `/api/questions` sai | Đã sửa | **ĐÃ SỬA** cho `POST/PUT/DELETE` (`AdminInterceptor` cho qua `GET`, chặn `403` khi ghi) |
| 5 | Không giới hạn đăng nhập sai 3 lần (HTTP 429) | Đã sửa | **ĐÃ SỬA Ở WP-2** (`LoginAttemptServiceImpl` + bảng `login_attempts` trong CSDL, khóa 5 phút HTTP `429`) |
| 6 | Alias `/api/nopbai/*` bị 404 | Đã sửa | **ĐÃ SỬA Ở WP-2** (`NopBaiController` map cả `/api/exam` và `/api/nopbai`) |
| 7 | `userId`/`maBaiLam` dạng chuỗi gây 500 `ClassCastException` | Đã sửa | **ĐÃ SỬA** (`NopBaiController.toInteger` & `ExamResultController.soNguyen`) |
| 8 | Nộp bài rỗng/đề không câu tự gán 10, lỗi FK 500 | Đã sửa | **ĐÃ SỬA Ở WP-2** (`answers` null/trắng thủ công trả `400`, đề rỗng `400`, đề không tồn tại `404`; `autoSubmit: true` hết giờ chấm `0` điểm & lưu DB) |
| 9 | API câu hỏi trả `200` khi 404/lỗi, đáp án `'E'` lỗi 500 | Đã sửa | **ĐÃ SỬA Ở WP-2** (`QuestionController` chuẩn hóa JSON `{success, message}` với HTTP `404`/`400`/`200`; giữ `200` khi `POST` để bảo toàn test cũ) |
| 10 | 13 test bị `@Disabled` | Đã sửa | **ĐÃ SỬA** (`47/47` test đang chạy bình thường gồm `SpaRoutingTest` và `Wp2SecurityAndExamTest`) |
| 11 | `index.html` nộp bài bằng URL tương đối | Đã sửa | **ĐÃ SỬA Ở WP-1** (toàn bộ dùng React `API_BASE` & xóa bản `static/` cũ) |
| 12 | Lưu mật khẩu plaintext trong DB | Đã sửa | **ĐÃ SỬA** khi đăng ký & tự nâng cấp khi đăng nhập, nhưng seed trong `gotoeic.sql` & `data.sql` vẫn khởi tạo `'123456'` (chuẩn hóa ở WP-3) |
| 13 | `/api/exam/submit` tin client `userId` | Chưa sửa | **ĐÃ SỬA Ở BACKEND** (`NopBaiController` lấy từ `@SessionAttribute("userId")`) |
| 14 | `GET /api/exams/{id}` và `/api/exam/info/{id}` lộ `correctAnswer` | Chưa sửa | **ĐÃ SỬA TRIỆT ĐỂ Ở WP-2** (`QuestionDtoMapper` ẩn `correctAnswer` & `explanation` ở `/api/exams/{id}`, `/api/exam/info/{id}`, `/api/questions*` với Guest/Student; tách `/api/admin/questions*` & `/api/admin/exams/{id}` cho Admin) |
| 15 | Bộ đếm đăng nhập sai mất khi restart | Chấp nhận | **ĐÃ PHÒNG NGỪA Ở WP-2** (lưu trạng thái khóa bền vững trong bảng `login_attempts` của CSDL, không chỉ RAM) |
| 16 | Lệch công thức TOEIC FE (`*85+100`) vs BE (`ratio*990`) | Cần thống nhất | `confirmSubmitExam` đã dùng BE, **`openHistoryModal` vẫn giữ công thức sai** |
| 17 | Dashboard Admin hiển thị số cứng | Chưa làm | **ĐÃ SỬA MỘT PHẦN** ở `frontend/admin.html` (3 KPI + Part + đề), **chưa sửa** khối Phổ điểm & Lịch sử nộp, và `static/admin.html` vẫn số cứng hoàn toàn |
| 18 | `./mvnw` thiếu quyền +x trên macOS | Ghi nhận | Vẫn giữ nguyên; trên Windows/sandbox JDK 21 phát sinh thêm lỗi dynamic attach Mockito cần cấu hình Surefire `argLine` |
