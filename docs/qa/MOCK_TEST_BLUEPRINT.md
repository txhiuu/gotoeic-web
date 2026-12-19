# MOCK TEST BLUEPRINT – GOTOEIC (TRÍCH XUẤT TỪ MOCK TEST 01 & 02)

**Nguồn tham chiếu trực tiếp:**
- Schema & Catalog: `database/schema/gotoeic.sql`
- Blueprint gốc (Mock 01): `database/seed/MockTest01_Full4Skills.sql`, `database/seed/MockTest01_Split_LR_SW.sql`
- Blueprint đối chiếu (Mock 02): `database/seed/MockTest02_LR_SW.sql`
- Kiểm thử chuẩn: `MockTest01Full4SkillsTest.java`, `MockTestExpansionSplitTest.java`
- Frontend & API thực thi: `ExamRoomPage.jsx`, `AudioExamPlayer.jsx`, `StimulusCard.jsx`, `SpeakingTaskPanel.jsx`, `WritingTaskPanel.jsx`, `ExamController.java`, `SpeakingWritingController.java`

---

## 1. Kiến trúc tách đề & Định danh chuẩn

Mỗi bộ Mock Test hoàn chỉnh gồm **219 câu hỏi/nhiệm vụ**, **42 Stimuli** và **73 Media Assets**, được tách thành 2 đề độc lập theo quy ước của `MockTest01_Split_LR_SW.sql` và `MockTest02_LR_SW.sql`:

| Thuộc tính | Đề Listening & Reading (`*_LR`) | Đề Speaking & Writing (`*_SW`) |
|---|---|---|
| **Quy ước `exam_code`** | `GOTOEIC_MOCK_TEST_0X_LR` | `GOTOEIC_MOCK_TEST_0X_SW` |
| **Thời lượng tổng (`exams.duration_minutes`)** | `120` phút | `80` phút |
| **Số Section (`exam_sections`)** | `2` (`LISTENING`: `45p` / `100` câu; `READING`: `75p` / `100` câu) | `2` (`SPEAKING`: `20p` / `11` task; `WRITING`: `60p` / `8` task) |
| **Trạng thái công khai mặc định (`is_public`)** | `FALSE` (Admin xét duyệt & bật công khai sau) | `FALSE` (Admin xét duyệt & bật công khai sau) |
| **Thứ tự `order_index` trong `exams_questions`** | `1..200` liên tục (Part 1 → Part 7) | `1..19` liên tục (`SPK Q1..11` → `WRT Q1..8`) |

---

## 2. Listening Blueprint (100 câu · 45 phút)

| Part | Số câu | Stimuli | `question_type` | `hide_content_during_test` | `hide_options_during_test` | `play_limit` | Media liên kết |
|---|---|---|---|---|---|---|---|
| **Part 1** | `6` | `0` | `MCQ` | `FALSE` | `TRUE` | `1` | `6` ảnh JPG (`p1_q01..06.jpg`) + `6` audio MP3 (`p1_q01..06.mp3`) gắn trực tiếp trên `questions` |
| **Part 2** | `25` | `0` | `MCQ` | `TRUE` | `TRUE` | `1` | `25` audio MP3 (`p2_q01..25.mp3`) gắn trực tiếp trên `questions`; `option_d = NULL` |
| **Part 3** | `39` (`13 × 3`) | `13` (`AUDIO_GROUP`) | `MCQ` | `FALSE` | `FALSE` | `1` | `13` audio MP3 (`p3_c01..13.mp3`) gắn trên `stimuli.audio_url` + đồng bộ vào câu thuộc nhóm |
| **Part 4** | `30` (`10 × 3`) | `10` (`AUDIO_GROUP`) | `MCQ` | `FALSE` | `FALSE` | `1` | `10` audio MP3 (`p4_t01..10.mp3`) gắn trên `stimuli.audio_url` + đồng bộ vào câu thuộc nhóm |

### Đặc điểm nghiệp vụ & Hiển thị Listening trích xuất từ DB & Frontend:
- **Part 1 (6 câu):** Câu dẫn chuẩn (`"Look at the picture marked number X in your test book."`), 4 phương án A/B/C/D mô tả hành động/trạng thái ở thì hiện tại tiếp diễn hoặc bị động hiện tại. Khi đang thi (`hide_options_during_test = TRUE`), `ExamRoomPage.jsx` hiển thị `"Phương án A/B/C/D (nghe trong audio)"`; sau khi nộp, trang Review mở khóa toàn bộ 4 phương án, `transcript_en`, `transcript_vi`, `explanation_detail`.
- **Part 2 (25 câu):** Câu hỏi 3 phương án (`A`, `B`, `C`; `option_d = NULL`). Trên cả Mock 01 và Mock 02, 25 câu bao phủ đều 4 nhóm: Wh-question (Mock 01: `13`, Mock 02: `12`), Yes/No (`5` / `9`), Choice `or` (`2` / `2`), Tag/Negative/Statement (`5` / `2`). Khi đang thi, `hide_content_during_test = TRUE` và `hide_options_during_test = TRUE`.
- **Part 3 (39 câu = 13 hội thoại × 3 câu):** Mỗi hội thoại có `stimulus_type = 'AUDIO_GROUP'`, gồm hội thoại 2 người hoặc 3 người (Mock 01: 2 hội thoại 3 người là `C02`, `C12`; Mock 02: `C02`, `C12`). Các dạng câu hỏi theo chuẩn ETS: mục đích/chủ đề/địa điểm, chi tiết cụ thể, câu hỏi hàm ý/ý định người nói (`"...what does the speaker mean/imply when..."`) và hành động tiếp theo.
- **Part 4 (30 câu = 10 bài nói × 3 câu):** Bao phủ các thể loại đặc trưng trên Mock 01/02: Voicemail, Airport/Venue Announcement, Radio Ad/Weather Report, Onboarding/Safety Tour Briefing, Team Meeting Update, Customer Hotline, Keynote/Event Introduction, có câu hỏi hàm ý (`MT02_P4_T05_Q03`).
- **Phát audio & Khóa tua lại:** Ở chế độ `FULL_TEST`, `ExamRoomPage.jsx` truyền `lockAudioReplay={isListeningStrict}` và `playLimit = 1` vào `AudioExamPlayer.jsx` (chỉ phát 1 lần qua `<audio>`). Một `StimulusCard` hiển thị 1 `AudioExamPlayer` dùng chung cho cả 3 câu cùng nhóm.

---

## 3. Reading Blueprint (100 câu · 75 phút)

| Part | Số câu | Stimuli | Cấu trúc nhóm & Định dạng |
|---|---|---|---|
| **Part 5** | `30` | `0` | `30` câu đơn độc lập (`MCQ`, `option_a..d` đầy đủ), kiểm tra ngữ pháp (Từ loại, Thì, Bị động, Thức giả định, Liên từ/Giới từ, Mệnh đề quan hệ, Hòa hợp chủ-vị, Song song, Đảo ngữ) và từ vựng công sở / collocation. Độ khó phân bổ từ `Beginner (250-450)` tới `Advanced (855-990)` (Mock 01: `7/14/7/2`; Mock 02: `11/11/6/2`). |
| **Part 6** | `16` (`4 × 4`) | `4` (`PASSAGE`) | `4` đoạn văn có 4 chỗ trống `[1]..[4]` (Email, Memo, Notice, Article). **Mỗi đoạn có 3 câu ngữ pháp/từ vựng/liên từ và 1 câu điền cả câu (`Sentence Insertion`)** (`MT01`: `G01_Q03`, `G02_Q02`, `G03_Q01`, `G04_Q04`; `MT02`: `G01_Q03`, `G02_Q02`, `G03_Q03`, `G04_Q02`). |
| **Part 7 Đơn** | `29` | `9` (`SINGLE_PASSAGE`) | `9` bài đọc 1 văn bản (`documents_json` gồm `1` phần tử). Đúng **`7` bài × `3` câu + `2` bài × `4` câu** (`S04` và `S06` đều `4` câu trên cả Mock 01 & Mock 02 = `21 + 8 = 29`). Thể loại: Text Chat Thread, Internal/Employee Notice, Email, Advertisement/Job Ad, Policy Memo, Customer Letter/Itinerary, Newspaper/Business Article, Purchase Invoice/Report. |
| **Part 7 Đa đoạn** | `25` (`5 × 5`) | `5` (`MULTIPLE_PASSAGE`) | **`3` bài Double Passage (`2` văn bản × `5` câu = `15`) + `2` bài Triple Passage (`3` văn bản × `5` câu = `10`)** (`M01..M03` là 2 docs; `M04..M05` là 3 docs). Câu hỏi yêu cầu đối chiếu thông tin chéo giữa các văn bản, suy luận và tìm từ đồng nghĩa. |

- **Cách trình bày đáp án & giải thích:** Mọi câu MCQ lưu `explanation` (tóm tắt) và `explanation_detail` (JSON chuẩn gồm `whyCorrect`, `wrongOptions {A,B,C,D}`, `translationVi`, `optionsVi`, `vocabulary`, `grammar`, `trapTip`, `transcriptEvidence`), chỉ được mở trả sau khi nộp bài qua `POST /api/exam/submit` hoặc `GET /api/history/{id}/details` (`SUBMITTED`).

---

## 4. Speaking Blueprint (11 nhiệm vụ · 20 phút)

Trích xuất chính xác từ `MockTest01_Full4Skills.sql`, `MockTest02_LR_SW.sql` và `SpeakingTaskPanel.jsx`:

| Task | Dạng nhiệm vụ (`keywords`) | Đầu vào (`Stimulus / Media`) | `prep_seconds` | `response_seconds` | `play_limit` | Cấu trúc `Sample Answer` & `Rubric` |
|---|---|---|---|---|---|---|
| **Q1** | Read a text aloud | Đoạn văn thông báo / hướng dẫn (`~65–70` từ) | `45`s | `45`s | `NULL` | Sample văn bản có ký hiệu ngắt nhịp (`/`, `//`) + Rubric 3–4 gạch đầu dòng (âm cuối, ngữ điệu liệt kê, nhấn trọng âm) |
| **Q2** | Read a text aloud | Đoạn văn quảng cáo / cửa hàng (`~60–70` từ) | `45`s | `45`s | `NULL` | Sample có dấu ngắt nhịp + Rubric phát âm, lên/xuống giọng câu hỏi mở |
| **Q3** | Describe a picture | Ảnh JPG (`spk_q03.jpg`) | `45`s | `30`s | `NULL` | Sample 4–5 câu (`~64–76` từ: không gian, nhân vật tiền cảnh, hành động hiện tại tiếp diễn, hậu cảnh) + Rubric |
| **Q4** | Describe a picture | Ảnh JPG (`spk_q04.jpg`) | `45`s | `30`s | `NULL` | Sample 4–5 câu (`~57–76` từ) + Rubric mô tả vị trí không gian |
| **Q5** | Respond to questions | Prompt văn bản + Audio câu hỏi (`spk_q05.mp3`) | `3`s | `15`s | `1` | Sample ngắn gọn 2 câu (`~32–38` từ) + `transcript_vi` câu hỏi + Rubric |
| **Q6** | Respond to questions | Audio câu hỏi (`spk_q06.mp3`) cùng chủ đề khảo sát | `3`s | `15`s | `1` | Sample 2 câu (`~32–33` từ) + Rubric |
| **Q7** | Respond to questions | Audio câu hỏi nêu lựa chọn/lý do (`spk_q07.mp3`) | `3`s | `30`s | `1` | Sample 3–4 câu (`~63–65` từ, 2 lý do) + Rubric |
| **Q8** | Respond using information provided | Stimulus `MT0X_SPK_INFO_01` (`SCHEDULE_INFO`, 1 bảng lịch có phần `CANCELLED` & `[UPDATED/NEWLY ADDED]`) + Audio `spk_q08.mp3` | `45`s | `15`s | `1` | Đọc chính xác thời gian/địa điểm/diễn giả (`~23–25` từ) + Rubric |
| **Q9** | Respond using information provided | Dùng chung `MT0X_SPK_INFO_01` + Audio `spk_q09.mp3` (hỏi về mục bị hủy/thay đổi) | `3`s | `15`s | `1` | Đính chính mục đã hủy & thông tin thay thế (`~41–45` từ) + Rubric |
| **Q10** | Respond using information provided | Dùng chung `MT0X_SPK_INFO_01` + Audio `spk_q10.mp3` (**nghe 2 lần**) | `3`s | `30`s | `2` | Tổng hợp toàn bộ các phiên khớp điều kiện (`~47–53` từ) + Rubric |
| **Q11** | Express an opinion | Đề bài nêu quan điểm công việc/xã hội | `45`s | `60`s | `NULL` | Sample 1 đoạn đầy đủ (`~101–106` từ, quan điểm + 2 luận điểm + ví dụ) + Rubric |

- **Lưu trữ & tự đánh giá Speaking:** `SpeakingTaskPanel.jsx` thu âm qua trình duyệt `MediaRecorder` và tải tệp lên `POST /api/exam/speaking/upload-recording` (`SpeakingWritingController`), lưu asset vào `media_assets` (`RECORDING`), lưu metadata vào `speaking_submissions` và gắn vào `user_exam_details` (`audio_response_url`, `grading_status = 'PENDING_REVIEW'` / tự đánh giá kèm `sample_answer` và `rubric`, không gán điểm AI giả).

---

## 5. Writing Blueprint (8 nhiệm vụ · 60 phút)

Trích xuất chính xác từ `MockTest01_Full4Skills.sql`, `MockTest02_LR_SW.sql` và `WritingTaskPanel.jsx`:

| Task | Loại nhiệm vụ | Đầu vào | `response_seconds` | `time_note` & `keywords` | Sample & Giới hạn từ |
|---|---|---|---|---|---|
| **Q1–Q5** | Write a sentence based on a picture (`5` câu) | `5` ảnh JPG (`wrt_q01..05.jpg`) + cặp 2 từ bắt buộc | `96`s/câu (`8` phút chung cho Q1–Q5) | `8 phút chung cho Câu 1–5`; `keywords = "word1 / word2"` (để `WritingTaskPanel` check realtime từng từ khóa) | `1` câu tiếng Anh hoàn chỉnh (`~14–19` từ), `level`: Q1–Q2 `Beginner`, Q3–Q5 `Intermediate` |
| **Q6** | Respond to a written request (Email 1) | Email công việc kèm 3 gạch đầu dòng nhiệm vụ | `600`s (`10` phút) | `10 phút · Phản hồi email yêu cầu`; `keywords` liệt kê các yêu cầu bắt buộc | Sample email chuẩn (`~114–118` từ) + Rubric kiểm tra đủ ý & văn phong |
| **Q7** | Respond to a written request (Email 2) | Email khiếu nại/sự cố kèm 3 yêu cầu xử lý | `600`s (`10` phút) | `10 phút · Phản hồi email phàn nàn / khiếu nại`; `keywords` mô tả cấu trúc 3 phần | Sample email chuẩn (`~129–151` từ) + Rubric |
| **Q8** | Write an opinion essay | Đề bài nêu 2 luồng quan điểm | `1800`s (`30` phút) | `30 phút · Bài luận tối thiểu ~300 từ`; `WritingTaskPanel` hiển thị thanh tiến độ mục tiêu **300 từ** | Sample bài luận 4 đoạn (`~261–300+` từ, mức `Advanced (855-990)`) + Rubric ETS 0–5 |

- **Lưu nháp & tự đánh giá Writing:** `WritingTaskPanel.jsx` đếm từ theo thời gian thực, kiểm tra từ khóa Q1–Q5, thanh tiến độ 300 từ cho Q8, lưu nháp lên `POST /api/exam/writing/save-draft` (`writing_submissions`), và khi nộp qua `POST /api/exam/submit`, bài viết lưu vào `user_exam_details` để học viên đối chiếu với `sample_answer` và `rubric`.

---

## 6. Bảng đối chiếu Blueprint chuẩn (Mock 01 – Mock 02 – Áp dụng Mock 03/04)

| Nội dung | Mock Test 01 (`MT01`) | Mock Test 02 (`MT02`) | Blueprint bắt buộc áp dụng cho Mock 03 / 04 |
|---|---|---|---|
| **Listening Part 1** | `6` câu (`6` JPG + `6` MP3) | `6` câu (`6` JPG + `6` MP3) | **Giữ nguyên `6` câu** (`6` JPG + `6` MP3, `hide_options=TRUE`) |
| **Listening Part 2** | `25` câu (`25` MP3, `option_d=NULL`) | `25` câu (`25` MP3, `option_d=NULL`) | **Giữ nguyên `25` câu** (`25` MP3, `option_d=NULL`, ẩn đề + đáp án khi thi) |
| **Listening Part 3** | `39` câu (`13` hội thoại × `3` câu, `13` MP3) | `39` câu (`13` hội thoại × `3` câu, `13` MP3) | **Giữ nguyên `39` câu** (`13` Stimuli `AUDIO_GROUP`, có hội thoại 3 người) |
| **Listening Part 4** | `30` câu (`10` bài nói × `3` câu, `10` MP3) | `30` câu (`10` bài nói × `3` câu, `10` MP3) | **Giữ nguyên `30` câu** (`10` Stimuli `AUDIO_GROUP`, có câu hỏi ý định) |
| **Reading Part 5** | `30` câu (`7` B / `14` I / `7` UI / `2` A) | `30` câu (`11` B / `11` I / `6` UI / `2` A) | **Giữ nguyên `30` câu** ngữ pháp & từ vựng đa dạng, có cả `Advanced` |
| **Reading Part 6** | `16` câu (`4` bài × `4` câu, mỗi bài 1 câu chèn câu) | `16` câu (`4` bài × `4` câu, mỗi bài 1 câu chèn câu) | **Giữ nguyên `16` câu** (`4` bài `PASSAGE`, mỗi bài 3 ngữ pháp/từ vựng + 1 chèn câu) |
| **Reading Part 7** | `54` câu (`9` đơn [7×3 + 2×4 = `29`] + `5` đa [3×2-doc + 2×3-doc = `25`]) | `54` câu (`9` đơn [7×3 + 2×4 = `29`] + `5` đa [3×2-doc + 2×3-doc = `25`]) | **Giữ nguyên `54` câu** (`9` `SINGLE_PASSAGE` `29` câu + `5` `MULTIPLE_PASSAGE` `25` câu) |
| **Speaking** | `11` nhiệm vụ (`2` JPG, `6` MP3, `1` `SCHEDULE_INFO`) | `11` nhiệm vụ (`2` JPG, `6` MP3, `1` `SCHEDULE_INFO`) | **Giữ nguyên `11` nhiệm vụ** đúng thứ tự Q1–Q11, đúng `prep`/`resp`/`play_limit` |
| **Writing** | `8` nhiệm vụ (`5` JPG, `2` Email, `1` Essay) | `8` nhiệm vụ (`5` JPG, `2` Email, `1` Essay) | **Giữ nguyên `8` nhiệm vụ** (`96`s/ảnh Q1–Q5, `600`s Q6–Q7, `1800`s Q8) |
| **Tổng cộng / Bộ** | **`219` câu/task · `42` Stimuli · `73` Media** | **`219` câu/task · `42` Stimuli · `73` Media** | **`219` câu/task (`200` LR + `19` SW) · `42` Stimuli · `73` Media** |
