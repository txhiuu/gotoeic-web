# RELEASE READINESS CHECKLIST – GOTOEIC (WP-8)

Bảng đối chiếu điều kiện bàn giao cuối cùng dựa trên mục 12 & 13 của WP-8. **Không đánh dấu `[x]` cho các hạng mục chưa chạy thực tế.**

## 1. Hạng mục Kiểm thử & Kỹ thuật Tự động (Developer Verified)

- [x] Toàn bộ JUnit / MockMvc Backend test suite (`.\mvnw.cmd clean test`) đạt `100% PASS` sau cleanup & refactor đường dẫn (`100/100 PASS`, 0 failures/errors/skipped)
- [x] Frontend Vite Production Build (`npm run build`) thoát mã `0`, không còn cảnh báo chunk `> 500 kB` (`265.71 kB` main bundle), xuất đầy đủ vào `backend/src/main/resources/static/`
- [x] Không còn defect mức **Critical** hoặc **High** nào chưa xử lý trong mã nguồn ứng dụng (`DEF-001`..`DEF-006` ở mức Medium/Low đã xử lý)
- [x] Xác thực (`HttpSession` + `JSESSIONID` + BCrypt + brute-force `429`) và phân quyền (`Guest` / `STUDENT` / `ADMIN`) được phủ JUnit tự động
- [x] Bảo vệ CSRF (`X-CSRF-TOKEN`) cho mọi mutation `/api/**` được phủ JUnit & cập nhật vào Postman Collection
- [x] Cả 4 kỹ năng TOEIC (`Listening`, `Reading`, `Speaking`, `Writing`) của `Mock Test 01` được phủ kiểm thử tích hợp Backend (`MockTest01Full4SkillsTest`)
- [x] Luồng nộp bài, idempotency (`submissionId`), tách điểm MCQ vs S&W, trả kết quả & chi tiết lịch sử `/api/history/{id}/details` đã kiểm thử
- [x] Phân hệ Admin WP-6 (`Dashboard`, `Users`, `Questions`, `Categories`, `Stimuli & Media`, `Exams`) được phủ đầy đủ test `Wp61`–`Wp64`
- [x] Excel Import (Validation Preview 2 bước, không ghi DB khi lỗi, rollback `@Transactional`, xóa tệp tạm) & Export `.xlsx`/`.csv` (UTF-8 BOM, chống Formula Injection `'`) được phủ test `Wp7AnalyticsImportExportTest`
- [x] Không chứa mật khẩu DB, SMTP secret, raw reset token trong code hay file cấu hình Git (`application.properties.example`, `.env.example`, `.gitignore`)
- [x] File khởi tạo database [`database/schema/gotoeic.sql`](../../database/schema/gotoeic.sql) & bộ seed [`database/seed/`](../../database/seed/) không còn bị `.gitignore` bỏ sót, sẵn sàng clone trên máy mới

## 2. Tài liệu Kỹ thuật & Bàn giao Tester (Delivery Artifacts)

- [x] Kế hoạch kiểm thử & Handoff: [QA_TEST_PLAN.md](../qa/QA_TEST_PLAN.md)
- [x] Bộ Test Case chi tiết (`52` scenarios = `50` Bắt buộc + `1` Điều kiện SMTP + `1` Khuyến nghị, `52/52 NOT RUN` ban đầu): [QA_TEST_CASES.md](../qa/QA_TEST_CASES.md)
- [x] Nhật ký Audit & Defect Log + mẫu báo lỗi: [QA_DEFECT_LOG.md](../qa/QA_DEFECT_LOG.md)
- [x] Mẫu Bằng chứng & Ký duyệt Tester (kèm nhật ký xác minh `toeic_web_qa`): [QA_TEST_EVIDENCE.md](../qa/QA_TEST_EVIDENCE.md)
- [x] Hướng dẫn Triển khai, Cấu hình Env & Backup/Restore: [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md)
- [x] Đồng bộ tài liệu tổng quan [README.md](../../README.md), [KIEM_THU.md](../qa/KIEM_THU.md), Postman Smoke Test [GoToeic.postman_collection.json](../api/GoToeic.postman_collection.json), OpenAPI [openapi.json](../api/openapi.json), [PROJECT_CLEANUP_REPORT.md](../PROJECT_CLEANUP_REPORT.md) và [QA_HANDOFF_VERIFICATION_REPORT.md](../qa/QA_HANDOFF_VERIFICATION_REPORT.md)

## 3. Hạng mục Chờ Tester Thực hiện Thủ công & Môi trường Live (PENDING HUMAN QA)

- [ ] **Phân tách & Xác minh Database QA (`toeic_web_qa`):** Tester tạo/restore database QA `toeic_web_qa` riêng biệt với `toeic_web_db`, xác minh Backend đang kết nối `toeic_web_qa`, và thực thi toàn bộ luồng CRUD + Analytics + Export/Import
- [ ] **Bảo toàn Mock Test 01 & Dữ liệu gốc:** Xác nhận sau đợt QA, `GOTOEIC_MOCK_TEST_01` trên `toeic_web_qa` vẫn đủ `219` câu, `42` stimuli, `73` tệp media, `4` sections và `toeic_web_db` không bị biến đổi ngoài ý muốn
- [ ] **Manual QA (`50 / 50` Test Case Bắt buộc trên Chrome & Edge):** Thực thi đủ `50` case `Bắt buộc: Có` (`26` Critical + `20` High + `4` Medium) trong [QA_TEST_CASES.md](../qa/QA_TEST_CASES.md) kèm cập nhật bằng chứng & Retest mọi lỗi `BUG-Txx`
- [ ] **Responsive UI Verification:** Kiểm tra thực tế ở `1920px`, `1440px`, `1366px`, `768px`, `390px`, `375px` (`TC-UI-01`..`TC-UI-04`) và ghi nhận `TC-UI-07` (`Khuyến nghị`)
- [ ] **Postman API Smoke Test Runner (`TC-SEC-10`):** Chạy trọn bộ `29` request Smoke Test (CSRF + Auth + Practice + Submit/Idempotency + History + Admin Read/Export) trên `toeic_web_qa` không gặp lỗi `403` ngoài ý muốn
- [ ] **Gmail SMTP thực tế (`TC-AUTH-10` – Tùy chọn theo cấu hình triển khai):** Nếu cấu hình SMTP thật khả dụng, xác nhận gửi/nhận email đặt lại mật khẩu thành công qua Gmail SMTP; nếu chưa có cấu hình SMTP thật, ghi rõ `BLOCKED` / `NOT RUN`
- [ ] **Production Security & HTTPS (`ENV-004`):** Cấu hình HTTPS TLS + `server.servlet.session.cookie.secure=true` trước khi phát hành thật (hiện **`NOT VERIFIED`**)
- [ ] **Chấp nhận các hạn chế đã biết:** Chủ dự án xác nhận chấp nhận `ARCH-001`, `ARCH-002`, `DOC-001` (`OpenApiConfig.java`) và phạm vi WP-5 `ProgressPage` (chưa có `/api/leaderboard` & `/api/stats/users/{id}`)

---

## 4. Ký xác nhận Đủ điều kiện Phát hành (Final Sign-Off)

- **QA Tester xác nhận:** `CHƯA HOÀN TẤT (52/52 NOT RUN — READY FOR TESTER HANDOFF)` — *Tên / Ngày / Chữ ký:* __________________
- **Chủ dự án nghiệm thu:** `CHỜ KẾT QUẢ QA THỦ CÔNG (NOT READY FOR PRODUCTION)` — *Tên / Ngày / Chữ ký:* __________________
