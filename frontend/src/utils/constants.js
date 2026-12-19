export const TOEIC_PARTS = [
  'Part 1',
  'Part 2',
  'Part 3',
  'Part 4',
  'Part 5',
  'Part 6',
  'Part 7',
];

export const ALL_QUESTION_PARTS = [...TOEIC_PARTS, 'Speaking', 'Writing'];

export const SKILL_SECTIONS_META = {
  LISTENING: {
    key: 'LISTENING',
    label: 'Listening Comprehension',
    shortLabel: 'Listening',
    viLabel: 'Kỹ năng Nghe',
    durationMinutes: 45,
    questionCount: 100,
    parts: ['Part 1', 'Part 2', 'Part 3', 'Part 4'],
    badgeClass: 'bg-teal-50 text-[#0e9384] border-teal-200',
    accentBg: 'bg-[#0e9384]',
    description: '100 câu (Part 1–4) · Audio phát 1 lần trong Full Test.',
  },
  READING: {
    key: 'READING',
    label: 'Reading Comprehension',
    shortLabel: 'Reading',
    viLabel: 'Kỹ năng Đọc',
    durationMinutes: 75,
    questionCount: 100,
    parts: ['Part 5', 'Part 6', 'Part 7'],
    badgeClass: 'bg-indigo-50 text-[#3e63dd] border-indigo-200',
    accentBg: 'bg-[#3e63dd]',
    description: '100 câu (Part 5–7) · Ngữ pháp, điền đoạn & đọc hiểu đơn/đa đoạn.',
  },
  SPEAKING: {
    key: 'SPEAKING',
    label: 'TOEIC Speaking',
    shortLabel: 'Speaking',
    viLabel: 'Kỹ năng Nói',
    durationMinutes: 20,
    questionCount: 11,
    parts: ['Speaking'],
    badgeClass: 'bg-rose-50 text-[#e5484d] border-rose-200',
    accentBg: 'bg-[#e5484d]',
    description: '11 nhiệm vụ nói chuẩn ETS kèm thu âm & rubric tự đánh giá.',
  },
  WRITING: {
    key: 'WRITING',
    label: 'TOEIC Writing',
    shortLabel: 'Writing',
    viLabel: 'Kỹ năng Viết',
    durationMinutes: 60,
    questionCount: 8,
    parts: ['Writing'],
    badgeClass: 'bg-amber-50 text-[#d97706] border-amber-200',
    accentBg: 'bg-[#d97706]',
    description: '8 nhiệm vụ viết câu theo tranh, email & bài luận kèm rubric.',
  },
};

export const PART_LABELS = {
  'Part 1': 'Part 1: Photographs (Mô tả tranh)',
  'Part 2': 'Part 2: Question-Response (Hỏi & Đáp)',
  'Part 3': 'Part 3: Conversations (Hội thoại ngắn)',
  'Part 4': 'Part 4: Talks (Bài nói ngắn)',
  'Part 5': 'Part 5: Incomplete Sentences (Hoàn thành câu)',
  'Part 6': 'Part 6: Text Completion (Hoàn thành đoạn văn)',
  'Part 7': 'Part 7: Reading Comprehension (Đọc hiểu)',
  Speaking: 'Speaking: Kỹ năng Nói',
  Writing: 'Writing: Kỹ năng Viết',
};

export const SKILLS_OVERVIEW = [
  {
    key: 'listening',
    label: 'Nghe',
    en: 'Listening',
    color: '#0e9384',
    bgClass: 'bg-teal-50 text-[#0e9384]',
    borderClass: 'border-t-[#0e9384]',
    desc: 'Mô tả tranh, hỏi đáp, hội thoại và bài nói ngắn theo chuẩn TOEIC.',
    meta: 'Part 1 - 4 · 100 câu',
  },
  {
    key: 'speaking',
    label: 'Nói',
    en: 'Speaking',
    color: '#e5484d',
    bgClass: 'bg-rose-50 text-[#e5484d]',
    borderClass: 'border-t-[#e5484d]',
    desc: 'Đề mẫu 6 dạng bài TOEIC Speaking kèm thời gian chuẩn bị và tiêu chí chấm.',
    meta: '6 dạng bài · 11 câu',
  },
  {
    key: 'reading',
    label: 'Đọc',
    en: 'Reading',
    color: '#3e63dd',
    bgClass: 'bg-indigo-50 text-[#3e63dd]',
    borderClass: 'border-t-[#3e63dd]',
    desc: 'Ngữ pháp, từ vựng và đọc hiểu văn bản kèm giải thích chi tiết.',
    meta: 'Part 5 - 7 · 100 câu',
  },
  {
    key: 'writing',
    label: 'Viết',
    en: 'Writing',
    color: '#d97706',
    bgClass: 'bg-amber-50 text-[#d97706]',
    borderClass: 'border-t-[#d97706]',
    desc: 'Viết câu theo tranh, trả lời email và viết bài luận nêu quan điểm.',
    meta: '3 dạng bài · 8 câu',
  },
];

export const SKILL_PRACTICE_CATALOG = {
  listening: {
    label: 'Nghe',
    en: 'Listening',
    color: '#0e9384',
    filterGroup: 'lr',
    intro: 'Phần Nghe gồm 100 câu (Part 1–4), thời gian khoảng 45 phút.',
    items: [
      { name: 'Part 1: Mô tả tranh', desc: 'Chọn câu mô tả đúng nhất bức tranh.', count: '6 câu' },
      { name: 'Part 2: Hỏi đáp', desc: 'Chọn câu trả lời phù hợp với câu hỏi.', count: '25 câu' },
      { name: 'Part 3: Hội thoại ngắn', desc: 'Nghe đoạn hội thoại và trả lời 3 câu hỏi.', count: '39 câu' },
      { name: 'Part 4: Bài nói ngắn', desc: 'Nghe thông báo, bản tin, bài giới thiệu.', count: '30 câu' },
    ],
  },
  speaking: {
    label: 'Nói',
    en: 'Speaking',
    color: '#e5484d',
    filterGroup: 'sw',
    intro: 'Phần Nói gồm 11 câu (6 dạng bài) đánh giá phát âm, ngữ điệu và lập luận.',
    items: [
      { name: 'Đọc đoạn văn', desc: 'Đọc to đoạn văn ngắn, chú ý phát âm và ngữ điệu.', count: '2 câu' },
      { name: 'Mô tả tranh', desc: 'Mô tả chi tiết những gì bạn thấy trong tranh.', count: '1 câu' },
      { name: 'Trả lời câu hỏi', desc: 'Trả lời nhanh 3 câu hỏi về một chủ đề quen thuộc.', count: '3 câu' },
      { name: 'Trả lời dựa trên thông tin cho sẵn', desc: 'Dùng lịch trình hoặc bảng biểu để trả lời.', count: '3 câu' },
      { name: 'Đề xuất giải pháp', desc: 'Nghe tin nhắn thoại và đề xuất cách giải quyết.', count: '1 câu' },
      { name: 'Nêu quan điểm', desc: 'Trình bày ý kiến của bạn về một vấn đề.', count: '1 câu' },
    ],
  },
  reading: {
    label: 'Đọc',
    en: 'Reading',
    color: '#3e63dd',
    filterGroup: 'lr',
    intro: 'Phần Đọc gồm 100 câu (Part 5–7), thời gian 75 phút.',
    items: [
      { name: 'Part 5: Hoàn thành câu', desc: 'Chọn từ hoặc cụm từ đúng ngữ pháp và ngữ nghĩa.', count: '30 câu' },
      { name: 'Part 6: Hoàn thành đoạn văn', desc: 'Điền từ hoặc câu còn thiếu vào đoạn văn.', count: '16 câu' },
      { name: 'Part 7: Đọc hiểu', desc: 'Đọc email, thông báo, bài báo và trả lời câu hỏi.', count: '54 câu' },
    ],
  },
  writing: {
    label: 'Viết',
    en: 'Writing',
    color: '#d97706',
    filterGroup: 'sw',
    intro: 'Phần Viết gồm 8 câu (3 dạng bài), thời gian khoảng 60 phút.',
    items: [
      { name: 'Viết câu theo tranh', desc: 'Dùng hai từ cho sẵn để viết câu mô tả tranh.', count: '5 câu' },
      { name: 'Trả lời yêu cầu bằng email', desc: 'Đọc email và viết thư trả lời phù hợp.', count: '2 câu' },
      { name: 'Viết bài luận nêu quan điểm', desc: 'Viết bài ngắn trình bày và bảo vệ ý kiến.', count: '1 câu' },
    ],
  },
};

export const HERO_SAMPLE_QUIZ = [
  {
    q: 'The manager requested that all employees _____ the safety training.',
    opts: ['attend', 'attends', 'attending', 'attended'],
    ans: 0,
    why: 'Cấu trúc: request that + S + (should) + V(bare).',
  },
  {
    q: 'The company will _____ a new product line next month.',
    opts: ['launch', 'launching', 'launched', 'launches'],
    ans: 0,
    why: 'Sau trợ động từ "will" dùng động từ nguyên mẫu (bare infinitive).',
  },
];

export const SW_REFERENCE_TASKS = {
  speaking: [
    {
      no: '1–2',
      name: 'Read a text aloud',
      vi: 'Đọc to đoạn văn',
      prep: '45 giây',
      resp: '45 giây',
      scale: '0–3',
      criteria: 'Phát âm; ngữ điệu và trọng âm',
      prompt:
        'Thank you for calling Green Valley Fitness Center. Our new yoga, cycling and swimming classes begin next Monday. To register, please visit our front desk, call our booking line, or sign up on our website. Members who register before Friday will receive a free water bottle.',
      tip: 'Ngắt hơi sau dấu phẩy, lên giọng ở các ý liệt kê "yoga, cycling and swimming", xuống giọng ở cuối câu.',
    },
    {
      no: '3–4',
      name: 'Describe a picture',
      vi: 'Mô tả tranh',
      prep: '45 giây',
      resp: '30 giây',
      scale: '0–3',
      criteria: 'Như câu 1–2, cộng ngữ pháp, từ vựng, tính mạch lạc',
      prompt:
        '(Tranh) Bốn đồng nghiệp ngồi quanh bàn họp; một người đứng chỉ vào biểu đồ trên màn chiếu, trên bàn có máy tính xách tay và cốc cà phê.',
      tip: 'Đi từ tổng quát đến chi tiết: "This picture was taken in a meeting room. In the middle, ... On the left, ... In the background, ..."',
    },
    {
      no: '5–7',
      name: 'Respond to questions',
      vi: 'Trả lời câu hỏi',
      prep: '3 giây mỗi câu',
      resp: '15 giây (câu 5, 6) · 30 giây (câu 7)',
      scale: '0–3',
      criteria: 'Như câu 3–4, cộng mức độ phù hợp và đầy đủ của nội dung',
      prompt:
        'Một công ty khảo sát thói quen đọc sách của người dân. (5) How often do you go to a bookstore? (6) What kind of books do you usually buy? (7) Do you prefer buying books online or in a store? Why?',
      tip: 'Câu 7 có 30 giây: nêu lựa chọn, đưa 2 lý do, kết bằng một câu tóm lại.',
    },
    {
      no: '8–10',
      name: 'Respond to questions using information provided',
      vi: 'Trả lời dựa trên thông tin cho sẵn',
      prep: '45 giây đọc thông tin, 3 giây mỗi câu',
      resp: '15 giây (câu 8, 9) · 30 giây (câu 10)',
      scale: '0–3',
      criteria: 'Như câu 5–7',
      prompt:
        'Lịch hội thảo "Digital Marketing 2026", thứ Bảy, phòng A2: 9:00 Khai mạc · 9:30 Mạng xã hội cho doanh nghiệp nhỏ · 11:00 Viết nội dung quảng cáo · 13:30 Phân tích số liệu khách hàng (đã hủy). Người gọi hỏi giờ bắt đầu, nội dung buổi sáng và buổi chiều.',
      tip: 'Đọc kỹ chi tiết bất thường (buổi bị hủy, đổi phòng) vì câu 9 hoặc 10 thường hỏi vào đó.',
    },
    {
      no: '11',
      name: 'Express an opinion',
      vi: 'Nêu quan điểm',
      prep: '45 giây',
      resp: '60 giây',
      scale: '0–5',
      criteria: 'Như câu 8–10, cộng lập luận có lý do và ví dụ',
      prompt:
        'Some companies allow employees to work from home several days a week. Do you think this is a good policy? Give specific reasons and examples to support your opinion.',
      tip: 'Khung 60 giây: quan điểm (10 giây) → lý do 1 + ví dụ (20 giây) → lý do 2 + ví dụ (20 giây) → kết luận (10 giây).',
    },
  ],
  writing: [
    {
      no: '1–5',
      name: 'Write a sentence based on a picture',
      vi: 'Viết câu theo tranh',
      time: '8 phút cho cả 5 câu',
      req: 'Dùng đủ 2 từ cho sẵn, được đổi dạng từ',
      scale: '0–3',
      criteria: 'Ngữ pháp; câu liên quan đến tranh',
      prompt:
        '(Tranh) Một người phụ nữ đứng chờ ở trạm xe buýt dưới trời mưa. Từ cho sẵn: "umbrella / because".',
      tip: 'Câu mẫu: "The woman is holding an umbrella because it is raining." Viết câu đơn, đúng ngữ pháp là đủ điểm.',
    },
    {
      no: '6–7',
      name: 'Respond to a written request',
      vi: 'Trả lời email',
      time: '10 phút mỗi câu',
      req: 'Làm đủ các nhiệm vụ đề yêu cầu',
      scale: '0–4',
      criteria: 'Chất lượng và sự đa dạng của câu; từ vựng; cách tổ chức',
      prompt:
        'Email từ quản lý tòa nhà: "We will renovate the staff kitchen next month. Please reply with two suggestions for new equipment and one question about the schedule."',
      tip: 'Đếm số nhiệm vụ trong đề (ở đây: 2 đề xuất + 1 câu hỏi) và trả lời đủ, có lời chào và lời kết.',
    },
    {
      no: '8',
      name: 'Write an opinion essay',
      vi: 'Viết bài luận nêu quan điểm',
      time: '30 phút',
      req: 'Bài hiệu quả thường từ 300 từ trở lên',
      scale: '0–5',
      criteria: 'Lý do và ví dụ hỗ trợ quan điểm; ngữ pháp; từ vựng; cách tổ chức',
      prompt:
        'Do you agree or disagree with the following statement? "It is better to work for a large company than a small one." Give reasons or examples to support your opinion.',
      tip: 'Bố cục 4–5 đoạn: mở bài nêu quan điểm, 2–3 đoạn thân mỗi đoạn một lý do có ví dụ, kết bài nhắc lại quan điểm.',
    },
  ],
};
