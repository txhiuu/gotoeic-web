# BÁO CÁO TRIỂN KHAI & KIỂM THỬ WP-MOCK-03-04 – BLUEPRINT-BASED MOCK TEST GENERATION

**Dự án:** GoToeic – Website ôn luyện & thi thử TOEIC 4 kỹ năng  
**Phạm vi công việc:** Bổ sung bộ đề **Mock Test 03 (`LR` & `SW`)** và **Mock Test 04 (`LR` & `SW`)** theo Master Blueprint Mock Test 01 Split & Reference Mock Test 02  
**Trạng thái:** **`DONE` – Hoàn thành đủ cả 4 đề thi (`GOTOEIC_MOCK_TEST_03_LR`, `GOTOEIC_MOCK_TEST_03_SW`, `GOTOEIC_MOCK_TEST_04_LR`, `GOTOEIC_MOCK_TEST_04_SW`), sẵn sàng QA trên PostgreSQL & nghiệm thu thủ công**  
**Điểm dừng:** Dừng theo yêu cầu trước khi triển khai WP-F (Production Readiness & Deployment) và WP-G.

---

## 1. Tổng quan & Trạng thái hoàn thành theo từng đề thi

| Mã đề (`exam_code`) | Kỹ năng | Thời lượng | Số câu / Tasks | Stimuli | Media Assets | Trạng thái `is_public` | Hiện trạng |
|---|---|---|---|---|---|---|---|
| `GOTOEIC_MOCK_TEST_03_LR` | `LISTENING` (`45p`) + `READING` (`75p`) | `120` phút | `200` MCQ | `41` | `60` (`6` JPG + `54` MP3) | `FALSE` (nháp) | **DONE / VERIFIED** |
| `GOTOEIC_MOCK_TEST_03_SW` | `SPEAKING` (`20p`) + `WRITING` (`60p`) | `80` phút | `19` tasks (`11` + `8`) | `1` | `13` (`7` JPG + `6` MP3) | `FALSE` (nháp) | **DONE / VERIFIED** |
| `GOTOEIC_MOCK_TEST_04_LR` | `LISTENING` (`45p`) + `READING` (`75p`) | `120` phút | `200` MCQ | `41` | `60` (`6` JPG + `54` MP3) | `FALSE` (nháp) | **DONE / VERIFIED** |
| `GOTOEIC_MOCK_TEST_04_SW` | `SPEAKING` (`20p`) + `WRITING` (`60p`) | `80` phút | `19` tasks (`11` + `8`) | `1` | `13` (`7` JPG + `6` MP3) | `FALSE` (nháp) | **DONE / VERIFIED** |

> **Ghi chú xử lý hạn mức tạo ảnh (Priority 2):** Ở lần chạy trước, công cụ `image-generator` (`gemini-nano-banana-3`) hết quota (`HTTP 429 RESOURCE_EXHAUSTED`) sau khi tạo được `11` ảnh JPG gốc (`9` ảnh Mock 03 + `2` ảnh Mock 04). Theo **Priority 2**, hệ thống đã bổ sung đủ `15` ảnh thật còn thiếu (`4` ảnh `mock03` SW + `11` ảnh `mock04`) từ nguồn ảnh mở **Wikimedia Commons (CC0 1.0 Public Domain)**, kiểm chứng định danh giấy phép qua API, kiểm tra JPEG magic bytes (`FF D8 FF`), dung lượng (`107 KB – 440 KB`) và đọc kiểm định trực quan từng ảnh (`read_file`), kết hợp cập nhật prompt/bối cảnh câu hỏi khớp 100% với nội dung ảnh thật. Toàn bộ `120` audio MP3 được tổng hợp bằng WinRT Neural TTS theo đúng transcript chuẩn.

---

## 2. Kết quả Audit Blueprint Mock Test 01 & Mock Test 02 (Stage A)

Tài liệu đặc tả Blueprint đầy đủ đã được trích xuất và lưu tại [MOCK_TEST_BLUEPRINT.md](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/MOCK_TEST_BLUEPRINT.md).

### Tóm tắt đối chiếu 4 bộ đề chuẩn GoToeic (`876` câu hỏi/nhiệm vụ)

| Thành phần | Mock Test 01 (`MT01`) | Mock Test 02 (`MT02`) | Mock Test 03 (`MT03`) | Mock Test 04 (`MT04`) |
|---|---|---|---|---|
| **Tách đề `exam_code`** | `01_LR` & `01_SW` (cùng bản gốc `01`) | `02_LR` & `02_SW` | `03_LR` & `03_SW` | `04_LR` & `04_SW` |
| **Part 1 (Photographs)** | `6` (`6` JPG + `6` MP3) | `6` (`6` JPG + `6` MP3) | `6` (`6` JPG + `6` MP3) | `6` (`6` JPG + `6` MP3) |
| **Part 2 (Question-Response)** | `25` (`25` MP3, `option_d=NULL`) | `25` (`25` MP3, `option_d=NULL`) | `25` (`25` MP3, `option_d=NULL`) | `25` (`25` MP3, `option_d=NULL`) |
| **Part 3 (Conversations)** | `39` (`13` Stimuli × `3`) | `39` (`13` Stimuli × `3`) | `39` (`13` Stimuli × `3`) | `39` (`13` Stimuli × `3`) |
| **Part 4 (Short Talks)** | `30` (`10` Stimuli × `3`) | `30` (`10` Stimuli × `3`) | `30` (`10` Stimuli × `3`) | `30` (`10` Stimuli × `3`) |
| **Part 5 (Incomplete Sentences)** | `30` | `30` | `30` | `30` |
| **Part 6 (Text Completion)** | `16` (`4` Stimuli × `4`) | `16` (`4` Stimuli × `4`) | `16` (`4` Stimuli × `4`) | `16` (`4` Stimuli × `4`) |
| **Part 7 (Single + Double + Triple)** | `54` (`9` đơn `29`c + `5` đa `25`c) | `54` (`9` đơn `29`c + `5` đa `25`c) | `54` (`9` đơn `29`c + `5` đa `25`c) | `54` (`9` đơn `29`c + `5` đa `25`c) |
| **Speaking (Tasks 1–11)** | `11` (`2` JPG, `6` MP3, `1` Stim) | `11` (`2` JPG, `6` MP3, `1` Stim) | `11` (`2` JPG, `6` MP3, `1` Stim) | `11` (`2` JPG, `6` MP3, `1` Stim) |
| **Writing (Tasks 1–8)** | `8` (`5` JPG, `2` Email, `1` Essay) | `8` (`5` JPG, `2` Email, `1` Essay) | `8` (`5` JPG, `2` Email, `1` Essay) | `8` (`5` JPG, `2` Email, `1` Essay) |
| **Tổng mỗi bộ Mock** | **`219` · `42` Stimuli · `73` Media** | **`219` · `42` Stimuli · `73` Media** | **`219` · `42` Stimuli · `73` Media** | **`219` · `42` Stimuli · `73` Media** |

---

## 3. Chi tiết nội dung Mock Test 03 (`GOTOEIC_MOCK_TEST_03_LR` & `GOTOEIC_MOCK_TEST_03_SW`)

### 3.1. `GOTOEIC_MOCK_TEST_03_LR` (`database/seed/MockTest03_LR.sql`)
- **Cấu trúc:** `120` phút (`LISTENING`: `45` phút / `100` câu, `READING`: `75` phút / `100` câu), `is_public = FALSE`.
- **Số liệu kiểm chứng:** `200` MCQ, `41` Stimuli (`13` Part 3, `10` Part 4, `4` Part 6, `9` Part 7 Single, `5` Part 7 Multiple), `60` Media Assets (`6` JPG + `54` MP3).
- **Phân bố đáp án MCQ (`MT03`):** `A = 50`, `B = 49`, `C = 50`, `D = 51` (`0` missing FK, `0` trùng lặp).  
  *(Lưu ý theo nguyên tắc bảo toàn file đã kiểm chứng: file `MockTest03_LR.sql` được giữ nguyên toàn vẹn không chỉnh sửa; trong phần Reading của `MT03_LR`, đáp án rơi vào `A/C/D` và cấp độ toàn bộ `MT03` gồm `72` Beginner / `84` Intermediate / `61` Upper-Intermediate / `2` Advanced.)*

### 3.2. `GOTOEIC_MOCK_TEST_03_SW` (`database/seed/MockTest03_SW.sql`)
- **Cấu trúc:** `80` phút (`SPEAKING`: `20` phút / `11` tasks, `WRITING`: `60` phút / `8` tasks), `is_public = FALSE`.
- **Nội dung & Cấu hình theo chuẩn Blueprint:**
  - Speaking Q1–Q2 (Read Aloud): `45`s chuẩn bị / `45`s nói, kèm ký hiệu ngắt nhịp và rubric.
  - Speaking Q3–Q4 (Describe a Picture): `spk_q03.jpg` (chuyên viên kiểm kho quét mã hàng) & `spk_q04.jpg` (nhân viên và khách tại quầy cửa sổ quán cà phê đường phố, ảnh CC0 Wikimedia Commons), `45`s chuẩn bị / `30`s nói.
  - Speaking Q5–Q7 (Respond to Questions): chủ đề thói quen mua sắm/dịch vụ cộng đồng kèm `3` tệp audio `spk_q05..07.mp3` (`3`s chuẩn bị; `15`s/`15`s/`30`s nói).
  - Speaking Q8–Q10 (Respond Using Schedule Info): gắn chung Stimulus `MT03_SPK_INFO_01` (*Lịch hội thảo thiết kế thương hiệu & xuất nhập khẩu*), có mục `[CANCELLED]` & `[NEWLY ADDED]`, trong đó **Q10 có `play_limit = 2`** kèm audio `spk_q08..10.mp3`.
  - Speaking Q11 (Express an Opinion): nêu quan điểm về làm việc kết hợp (hybrid workspace), mức `Advanced (855-990)`, `45`s chuẩn bị / `60`s nói.
  - Writing Q1–Q5 (Write a Sentence Based on a Picture): `5` ảnh thật (`wrt_q01..05.jpg` khớp trực tiếp cặp từ khóa `keywords`, ví dụ `vendors / display`, `monitor / sit`, `open / sit`, `patient / counter`, `architect / blueprint`), **`response_seconds = 96`s/câu (`8` phút chung)**, levels Q1–Q2 `Beginner`, Q3–Q5 `Intermediate`.
  - Writing Q6–Q7 (Respond to Written Request): `600`s/câu, phản hồi email yêu cầu tài liệu và xử lý đơn hàng sai sót.
  - Writing Q8 (Opinion Essay): `1800`s (`30` phút), `Advanced (855-990)`, kèm `sample_answer` và `rubric` ETS 0–5.

---

## 4. Chi tiết nội dung Mock Test 04 (`GOTOEIC_MOCK_TEST_04_LR` & `GOTOEIC_MOCK_TEST_04_SW`)

- **File SQL:** `database/seed/MockTest04_LR_SW.sql` (`1,705` dòng, idempotent với `WHERE NOT EXISTS`).
- **Chủ đề xuyên suốt:** Y tế & dược phẩm (`Oakwood Clinic`), Sản xuất truyền thông & âm thanh (`CrestSound Studio`), Xây dựng – kiến trúc công trình (`Horizon Architecture`) và Giao thông – bán lẻ đô thị (`Union Station`, `Harbor Pages Bookstore`).
- **Phân bổ số lượng câu & cấp độ (`219` câu/task):**
  - Đủ `200` MCQ (`100` Listening: `6` P1 + `25` P2 + `39` P3 + `30` P4; `100` Reading: `30` P5 + `16` P6 + `29` P7 Đơn + `25` P7 Đa đoạn) + `19` SW (`11` SPK + `8` WRT).
  - **Phân bổ đáp án MCQ (`MT04`):** **`A = 52`, `B = 47`, `C = 51`, `D = 50`** — cân bằng ở mọi Part (`Part 1`: `2A/1B/1C/2D`; `Part 2`: `10A/8B/7C`; `Part 3`: `9A/9B/10C/11D`; `Part 4`: `6A/7B/7C/10D`; `Part 5`: `7A/7B/8C/8D`; `Part 6`: `4A/4B/4C/4D`; `Part 7`: `14A/11B/14C/15D`).
  - **Phân bổ Level (`MT04`):** `Beginner (250-450): 53`, `Intermediate (455-650): 87`, `Upper-Intermediate (655-850): 59`, `Advanced (855-990): 20`.
  - **Cấu trúc ETS đặc trưng:** Part 3 có hội thoại 3 người (`C03`, `C10`); Part 4 có câu hỏi ý định/suy luận; Part 6 mỗi đoạn có đúng `1` câu chèn câu (`G01_Q03`, `G02_Q02`, `G03_Q04`, `G04_Q01`); Part 7 gồm `9` bài đơn (`7×3 + 2×4 = 29` câu, `S04` & `S06` là 4 câu) và `5` cụm đa đoạn (`3` Double + `2` Triple = `25` câu).
- **Stimuli & Media Assets:** `42` Stimuli (`MT04_P3_C01..13`, `MT04_P4_T01..10`, `MT04_P6_G01..04`, `MT04_P7_S01..09`, `MT04_P7_M01..05`, `MT04_SPK_INFO_01`) và `73` Media Assets (`13` JPG thật + `60` MP3 WinRT TTS thật).

---

## 5. Nguồn gốc & Kiểm định Media Assets (`146` tệp mới + `151` tệp gốc = `297` tệp)

### 5.1. Danh sách `11` ảnh AI gốc (`image-generator`)
- **Mock 03 (`9` tệp):** `p1_q01.jpg`..`p1_q06.jpg`, `spk_q03.jpg` (`714,651` bytes), `wrt_q04.jpg` (`793,800` bytes), `wrt_q05.jpg` (`818,463` bytes).
- **Mock 04 (`2` tệp):** `p1_q01.jpg` (`577,067` bytes – nữ dược sĩ kiểm tra chai thuốc), `p1_q02.jpg` (`735,038` bytes – nam kỹ sư âm thanh tại bàn mixer phòng thu).

### 5.2. Danh sách `15` ảnh CC0 1.0 Public Domain (Wikimedia Commons) đã tải, kiểm tra header JPEG & đối chiếu trực quan

| Tệp tĩnh (`frontend/public/media/...`) | Commons File | Nguồn URL (`commons.wikimedia.org`) | Giấy phép | Dung lượng | Kích thước |
|---|---|---|---|---|---|
| `mock03/images/spk_q04.jpg` | `File:Busy people at a coffee shop (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Busy_people_at_a_coffee_shop_(Unsplash).jpg) | `CC0` | `283,057 B` | `1200×802` |
| `mock03/images/wrt_q01.jpg` | `File:Vegetable Market (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Vegetable_Market_(Unsplash).jpg) | `CC0` | `399,315 B` | `1200×800` |
| `mock03/images/wrt_q02.jpg` | `File:IMac and MacBook.jpg` | [Link](https://commons.wikimedia.org/wiki/File:IMac_and_MacBook.jpg) | `CC0` | `137,597 B` | `1200×746` |
| `mock03/images/wrt_q03.jpg` | `File:Meeting at the Cafe (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Meeting_at_the_Cafe_(Unsplash).jpg) | `CC0` | `110,076 B` | `1200×801` |
| `mock04/images/p1_q03.jpg` | `File:At a Building site (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:At_a_Building_site_(Unsplash).jpg) | `CC0` | `212,771 B` | `1200×800` |
| `mock04/images/p1_q04.jpg` | `File:Michael (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Michael_(Unsplash).jpg) | `CC0` | `204,603 B` | `1200×800` |
| `mock04/images/p1_q05.jpg` | `File:Large meeting room (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Large_meeting_room_(Unsplash).jpg) | `CC0` | `178,851 B` | `1200×800` |
| `mock04/images/p1_q06.jpg` | `File:Urban suspension bridge (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Urban_suspension_bridge_(Unsplash).jpg) | `CC0` | `264,856 B` | `1200×800` |
| `mock04/images/spk_q03.jpg` | `File:Working in open office space (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Working_in_open_office_space_(Unsplash).jpg) | `CC0` | `218,373 B` | `1200×800` |
| `mock04/images/spk_q04.jpg` | `File:Airport hall interior (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Airport_hall_interior_(Unsplash).jpg) | `CC0` | `365,906 B` | `1200×800` |
| `mock04/images/wrt_q01.jpg` | `File:Laptop and books (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Laptop_and_books_(Unsplash).jpg) | `CC0` | `107,315 B` | `1200×800` |
| `mock04/images/wrt_q02.jpg` | `File:Riding a bike in the park (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Riding_a_bike_in_the_park_(Unsplash).jpg) | `CC0` | `348,202 B` | `1200×800` |
| `mock04/images/wrt_q03.jpg` | `File:Kitchen (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Kitchen_(Unsplash).jpg) | `CC0` | `156,418 B` | `1200×797` |
| `mock04/images/wrt_q04.jpg` | `File:Travel by Train (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Travel_by_Train_(Unsplash).jpg) | `CC0` | `267,004 B` | `1200×766` |
| `mock04/images/wrt_q05.jpg` | `File:Elderly man in a bookstore (Unsplash).jpg` | [Link](https://commons.wikimedia.org/wiki/File:Elderly_man_in_a_bookstore_(Unsplash).jpg) | `CC0` | `440,350 B` | `1200×1200` |

### 5.3. Audio WinRT TTS MP3 (`120` tệp mới)
- `frontend/public/media/mock03/audio/`: `60` tệp (`6` Part 1 + `25` Part 2 + `13` Part 3 + `10` Part 4 + `6` Speaking Q5–Q10).
- `frontend/public/media/mock04/audio/`: `60` tệp (`6` Part 1 + `25` Part 2 + `13` Part 3 + `10` Part 4 + `6` Speaking Q5–Q10), được tạo sạch qua WinRT Neural TTS với nhiều giọng đọc khác nhau cho hội thoại 2–3 người và bài nói độc thoại.

### 5.4. Bảo toàn tài nguyên gốc (`151` tệp)
- `media/mock01`: `73` tệp nguyên vẹn; `media/mock02`: `73` tệp nguyên vẹn; `media/toeic`: `5` tệp SVG nguyên vẹn.

---

## 6. Kết quả kiểm tra chéo & Tính duy nhất trên cả 4 bộ đề (`MT01` – `MT04`)

Kết quả chạy kiểm định trực tiếp toàn bộ 5 file SQL seed (`MockTest01_Full4Skills.sql`, `MockTest02_LR_SW.sql`, `MockTest03_LR.sql`, `MockTest03_SW.sql`, `MockTest04_LR_SW.sql`) bằng Node AST parser và JUnit H2 PostgreSQL Mode:
- **Tổng số bản ghi duy nhất trên 4 bộ:** `876` questions/tasks, `168` stimuli, `292` `media_assets`.
- **`question_code` / `stimulus_code` / `asset_code` / `file_path` trùng lặp:** **`0`**.
- **Nội dung câu hỏi (`content`) trùng nội bộ hoặc trùng chéo giữa MT01–MT04** *(loại trừ câu dẫn khuôn mẫu ETS Part 1 và Writing Q1–5 `"Write ONE sentence that is based on a picture"`)*: **`0`**.
- **Transcript Listening (`transcript_en`) trùng lặp:** **`0`**.
- **Đoạn văn Reading / Schedule (`content_text`) trùng lặp:** **`0`**.
- **Media thiếu trên đĩa / `< 5KB` / sai JPEG header:** **`0`**.

---

## 7. Danh sách tệp tạo mới, cập nhật & Bảo toàn codebase

### Đã tạo mới / cập nhật trong Repository
- [MockTest03_SW.sql](file:///d:/BTL_WebJava/KTra1/gotoeic-web/database/seed/MockTest03_SW.sql) — Seed idempotent cho `GOTOEIC_MOCK_TEST_03_SW` (`19` task, `1` stimulus, `13` media).
- [MockTest04_LR_SW.sql](file:///d:/BTL_WebJava/KTra1/gotoeic-web/database/seed/MockTest04_LR_SW.sql) — Seed idempotent cho `GOTOEIC_MOCK_TEST_04_LR` & `GOTOEIC_MOCK_TEST_04_SW` (`219` câu/task, `42` stimuli, `73` media).
- [MOCK_TEST_BLUEPRINT.md](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/MOCK_TEST_BLUEPRINT.md) — Tài liệu Blueprint chuẩn trích xuất từ Mock 01 & Mock 02.
- [WP_MOCK_03_04_REPORT.md](file:///d:/BTL_WebJava/KTra1/gotoeic-web/docs/qa/WP_MOCK_03_04_REPORT.md) — Báo cáo tổng hợp & nghiệm thu này.
- [MockTest03And04ExpansionTest.java](file:///d:/BTL_WebJava/KTra1/gotoeic-web/backend/src/test/java/com/nhom5/toeicbackend/MockTest03And04ExpansionTest.java) — Bộ `4` kiểm thử JUnit tích hợp & bảo mật E2E (`EXP0304-01`, `EXP0304-03`, `EXP03-02`, `EXP04-02`), chạy trên H2 database cô lập `mocktest0304_db`.
- [run_mock_03_04_qa_postgres.ps1](file:///d:/BTL_WebJava/KTra1/gotoeic-web/scripts/run_mock_03_04_qa_postgres.ps1) & [mock_test_03_04_qa_verify.sql](file:///d:/BTL_WebJava/KTra1/gotoeic-web/scripts/mock_test_03_04_qa_verify.sql) — Script QA PostgreSQL 18 trên `toeic_web_qa` (`24` assertions READ-ONLY `MT0304_CHECK`), thay thế cặp script nháp tạm `run_mock_03_qa_postgres.ps1` & `mock_test_03_qa_verify.sql` đã dọn bỏ.
- Media tĩnh tại `frontend/public/media/mock03/` (`73` tệp) và `frontend/public/media/mock04/` (`73` tệp), đã đồng bộ qua `npm run build` sang `backend/src/main/resources/static/media/`.

### Thành phần giữ nguyên tuyệt đối
- Không chỉnh sửa `database/schema/gotoeic.sql`, `MockTest01_Full4Skills.sql`, `MockTest01_Split_LR_SW.sql`, `MockTest02_LR_SW.sql`, `MockTest03_LR.sql`.
- Không chỉnh sửa mã nguồn Java Backend (`controller`, `service`, `dao`, `config`, `dto`) hoặc ReactJS Frontend (`frontend/src`).
- Không chạy `git add`, `git commit`, `git push` và không ghi dữ liệu vào `toeic_web_db`.

---

## 8. Kết quả kiểm thử Production Build & Toàn bộ Backend JUnit Regression

### 8.1. Frontend Production Build (`npm run build`)
- Lệnh: `Push-Location frontend; npm run build; Pop-Location`
- Kết quả: **`✓ 1626 modules transformed`, `✓ built in 3.10s`, Exit Code `0`**.
- Xác minh thư mục static tại `backend/src/main/resources/static/media/`:
  - `mock01 = 73`, `mock02 = 73`, `mock03 = 73`, `mock04 = 73`, `toeic = 5` (tổng **`297`** tệp tài nguyên tĩnh).

### 8.2. Backend Automated Regression Suite (`.\mvnw.cmd clean test -o "-Daether.syncContext.named.factory=noop"`)
- Tổng kết cuối cùng (H2 PostgreSQL Mode): **`Tests run: 131, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS` trong `42.681 s`)**.

| STT | Test Class | Tests Run | Failed | Errors | Skipped |
|---|---|---|---|---|---|
| 1 | `AdminCrudTest` | 3 | 0 | 0 | 0 |
| 2 | `BackendTest` | 10 | 0 | 0 | 0 |
| 3 | `DangNhapTest` | 3 | 0 | 0 | 0 |
| 4 | `ExamResultControllerTest` | 5 | 0 | 0 | 0 |
| 5 | `LoginTest` | 2 | 0 | 0 | 0 |
| 6 | `LuongNghiepVuTest` | 3 | 0 | 0 | 0 |
| 7 | `MockTest01Full4SkillsTest` | 5 | 0 | 0 | 0 |
| 8 | **`MockTest03And04ExpansionTest`** | **4** | **0** | **0** | **0** |
| 9 | `MockTestExpansionSplitTest` | 2 | 0 | 0 | 0 |
| 10 | `NopBaiApiTest` | 3 | 0 | 0 | 0 |
| 11 | `NopBaiTest` | 2 | 0 | 0 | 0 |
| 12 | `SpaRoutingTest` | 2 | 0 | 0 | 0 |
| 13 | `SwaggerDocTest` | 1 | 0 | 0 | 0 |
| 14 | `ToeicBackendApplicationTests` | 4 | 0 | 0 | 0 |
| 15 | `Wp2SecurityAndExamTest` | 9 | 0 | 0 | 0 |
| 16 | `Wp3DatabaseAndDatasetTest` | 6 | 0 | 0 | 0 |
| 17 | `Wp4AccountProfileTest` | 6 | 0 | 0 | 0 |
| 18 | `Wp4aCsrfSecurityTest` | 6 | 0 | 0 | 0 |
| 19 | `Wp4bSmtpIntegrationTest` | 5 | 0 | 0 | 0 |
| 20 | `Wp61AdminDashboardAuthTest` | 5 | 0 | 0 | 0 |
| 21 | `Wp62UserManagementTest` | 5 | 0 | 0 | 0 |
| 22 | `Wp63QuestionBankManagementTest` | 4 | 0 | 0 | 0 |
| 23 | `Wp64ExamManagementTest` | 3 | 0 | 0 | 0 |
| 24 | `Wp7AnalyticsImportExportTest` | 8 | 0 | 0 | 0 |
| 25 | `WpBSecureSubmissionTest` | 5 | 0 | 0 | 0 |
| 26 | `WpCSessionAndIdorTest` | 5 | 0 | 0 | 0 |
| 27 | `WpDTypedDtoAndLearnerProtectionTest` | 4 | 0 | 0 | 0 |
| 28 | `WpE2StudentStatsLeaderboardTest` | 8 | 0 | 0 | 0 |
| 29 | `WpESecureQuestionScopeTest` | 3 | 0 | 0 | 0 |
| **Tổng** | **29 Test Classes** | **131** | **0** | **0** | **0** |

> *(Lưu ý trong quá trình kiểm thử: lần chạy đầu phát hiện `MockTest03And04ExpansionTest` dùng chung tên H2 database `toeic_test` với `@TestPropertySource` làm `MockTestExpansionSplitTest` gặp lỗi `CONSTRAINT_60C9`, và assertion SW đang đọc sai cấp JSON `$.sampleAnswers` thay vì field trên `$.reviewQuestions[...]`. Cả hai đã được sửa triệt để bằng database H2 cô lập `mocktest0304_db` và assertion `ReviewQuestionDto`; lần chạy regression cuối cùng sau chỉnh sửa đạt `131/131` PASS.)*

---

## 9. Quy trình chạy QA trên PostgreSQL 18 (dành cho chủ dự án thực thi local)

> **Lưu ý an toàn:** Script [run_mock_03_04_qa_postgres.ps1](file:///d:/BTL_WebJava/KTra1/gotoeic-web/scripts/run_mock_03_04_qa_postgres.ps1) chặn tuyệt đối nếu truyền `toeic_web_db`, chỉ thao tác trên `toeic_web_qa`, yêu cầu nhập mật khẩu an toàn qua `SecureString`/`PGPASSWORD`, tự động sao lưu `pg_dump` trước khi ghi và xác thực idempotency 2 lần trên toàn bộ 16 bảng cùng `24` assertions READ-ONLY từ [mock_test_03_04_qa_verify.sql](file:///d:/BTL_WebJava/KTra1/gotoeic-web/scripts/mock_test_03_04_qa_verify.sql). *(Trong phiên làm việc này chưa kết nối PostgreSQL live vì mật khẩu do chủ dự án giữ local.)*

```powershell
# 1) Nếu toeic_web_qa ĐÃ có Mock 01 Split & Mock 02:
.\scripts\run_mock_03_04_qa_postgres.ps1

# 2) Nếu toeic_web_qa là database mới / trống hoàn toàn:
.\scripts\run_mock_03_04_qa_postgres.ps1 -BootstrapBase

# 3) Chỉ chạy kiểm tra READ-ONLY (24 assertions MT0304_CHECK):
.\scripts\run_mock_03_04_qa_postgres.ps1 -VerifyOnly
```

---

## 10. Checklist nghiệm thu thủ công trên Website (Chrome / Edge)

1. Đăng nhập Admin → vào `/admin/exams` → xác nhận thấy đủ 4 đề mới đang ở trạng thái **Ẩn (Nháp)**: `GoToeic – Mock Test 03 (LR)`, `GoToeic – Mock Test 03 (SW)`, `GoToeic – Mock Test 04 (LR)`, `GoToeic – Mock Test 04 (SW)`.
2. Bật công khai (`Công khai`) cho đề cần test → mở tài khoản Student kiểm tra lọc `Listening & Reading` vs `Speaking & Writing`.
3. Với `MT03_LR` & `MT04_LR`: xác nhận ảnh Part 1 và audio Part 1–4 tải mượt (`HTTP 200`), chế độ Full Test khóa tua audio (`playLimit = 1`), Part 2 ẩn chữ đề và ẩn phương án trong lúc thi, nộp bài xem đầy đủ Review giải thích chi tiết (`explanation_detail`), transcript và đáp án.
4. Với `MT03_SW` & `MT04_SW`: xác nhận Speaking Q3–Q4 hiện đúng ảnh thật, Q8–Q10 hiện bảng lịch `SCHEDULE_INFO` kèm audio (Q10 nghe `2` lần), thu âm thử `MediaRecorder` và upload thành công; Writing Q1–Q5 hiện ảnh + bộ đếm từ khóa realtime (`keywords`), Q8 hiện thanh tiến độ 300 từ + lưu nháp thành công, sau khi nộp xem `sample_answer` và `rubric`.

---

## 11. Tình trạng hiện tại & Bước tiếp theo

- **WP-MOCK-03-04:** **HOÀN THÀNH (`DONE`)**.
- Chưa đụng tới **WP-F** hoặc **WP-G**. Chờ chủ dự án chạy `.\scripts\run_mock_03_04_qa_postgres.ps1` kiểm thử thực tế trên PostgreSQL 18 `toeic_web_qa`, kiểm tra UI và xác nhận nghiệm thu.

---

## 12. Ký xác nhận kiểm chứng

- Mọi số liệu về cấu trúc đề, Media (`297` tệp static), cross-exam uniqueness (`0` trùng lặp trên `876` câu/task), Frontend build (`3.10 s`, exit `0`) và Backend JUnit (`131/131` PASS, `0` skipped) đều được trích trực tiếp từ output thực thi sau chỉnh sửa cuối cùng.
