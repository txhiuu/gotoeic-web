-- GoToeic Sample TOEIC Dataset (WP-3) - Idempotent SQL for PostgreSQL & H2.
-- Chay nhieu lan khong gay trung lap du lieu; giu nguyen du lieu cu.
-- Tong cong 56 cau hoi doc lap (2 cau khoi tao o De 01 + 44 cau L&R o De 02 + 10 cau Speaking & Writing o De 03).

-- 1. Parts (9 chuan TOEIC 4 ky nang)
INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 1', 'Photographs', 'LISTENING', 'Mo ta hinh anh trong phan Nghe TOEIC', 6, 1
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 1');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 2', 'Question-Response', 'LISTENING', 'Hoi - Dap ngan 3 lua chon A, B, C', 25, 2
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 2');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 3', 'Conversations', 'LISTENING', 'Hoi thoai ngan giua hai hoac ba nguoi', 39, 3
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 3');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 4', 'Short Talks', 'LISTENING', 'Bai noi / thong bao ngan doc thoai', 30, 4
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 4');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 5', 'Incomplete Sentences', 'READING', 'Dien vao cho trong ngu phap va tu vung', 30, 5
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 5');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 6', 'Text Completion', 'READING', 'Hoan thanh doan van / thu tin van phong', 16, 6
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 6');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Part 7', 'Reading Comprehension', 'READING', 'Doc hieu doan don va doan kep', 54, 7
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Part 7');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Speaking', 'TOEIC Speaking', 'SPEAKING', 'Luyen noi theo cac dang bai chuan ETS', 11, 8
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Speaking');

INSERT INTO parts (code, name, skill, description, default_question_count, sort_order)
SELECT 'Writing', 'TOEIC Writing', 'WRITING', 'Luyen viet cau, phan hoi email va bai luan', 8, 9
WHERE NOT EXISTS (SELECT 1 FROM parts WHERE code = 'Writing');

-- 2. Topics (8 chu de thuong gap trong TOEIC)
INSERT INTO topics (name, description)
SELECT 'Office & Business Operations', 'Quy trinh van phong, dieu hanh va quan ly noi bo'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Office & Business Operations');

INSERT INTO topics (name, description)
SELECT 'Meetings & Conferences', 'Hoi hop, thuyet trinh va lich trinh su kien'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Meetings & Conferences');

INSERT INTO topics (name, description)
SELECT 'Travel & Business Trips', 'Di chuyen, san bay, dat ve va khach san cong tac'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Travel & Business Trips');

INSERT INTO topics (name, description)
SELECT 'Finance & Accounting', 'Ngan sach, hoa don, thanh toan va bao cao tai chinh'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Finance & Accounting');

INSERT INTO topics (name, description)
SELECT 'Human Resources & Recruitment', 'Tuyen dung, dao tao va chinh sach nhan su'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Human Resources & Recruitment');

INSERT INTO topics (name, description)
SELECT 'Marketing & Sales', 'Quang ba san pham, don hang va doanh so ban hang'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Marketing & Sales');

INSERT INTO topics (name, description)
SELECT 'Technology & Manufacturing', 'Cong nghe thong tin, nha may, kho van va bao tri'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Technology & Manufacturing');

INSERT INTO topics (name, description)
SELECT 'Customer Service & Orders', 'Cham soc khach hang, dat hang, giao nhan va doi tra'
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE name = 'Customer Service & Orders');

-- 3. Levels (4 cap do)
INSERT INTO levels (name, description, sort_order)
SELECT 'Beginner (250-450)', 'Nen tang ngu phap va tu vung co ban', 1
WHERE NOT EXISTS (SELECT 1 FROM levels WHERE name = 'Beginner (250-450)');

INSERT INTO levels (name, description, sort_order)
SELECT 'Intermediate (455-650)', 'Trinh do trung cap giao tiep cong so thong dung', 2
WHERE NOT EXISTS (SELECT 1 FROM levels WHERE name = 'Intermediate (455-650)');

INSERT INTO levels (name, description, sort_order)
SELECT 'Upper-Intermediate (655-850)', 'Trinh do kha gioi, xu ly hoi thoai va van ban dai', 3
WHERE NOT EXISTS (SELECT 1 FROM levels WHERE name = 'Upper-Intermediate (655-850)');

INSERT INTO levels (name, description, sort_order)
SELECT 'Advanced (855-990)', 'Trinh do nang cao, phan tich ngu canh phuc tap', 4
WHERE NOT EXISTS (SELECT 1 FROM levels WHERE name = 'Advanced (855-990)');

-- Gan Topic & Level mac dinh cho cac cau khoi tao o De 01 neu chua gan (khong ghi de gia tri Admin da sua)
UPDATE questions
SET part_id = COALESCE(part_id, (SELECT id FROM parts WHERE code = 'Part 5')),
    question_type = COALESCE(NULLIF(question_type, ''), 'MCQ'),
    topic_id = COALESCE(topic_id, (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment')),
    level_id = COALESCE(level_id, (SELECT id FROM levels WHERE name = 'Intermediate (455-650)'))
WHERE content = 'The manager requested that all employees _____ the safety training.'
  AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL)
  AND EXISTS (SELECT 1 FROM parts WHERE code = 'Part 5')
  AND EXISTS (SELECT 1 FROM topics WHERE name = 'Human Resources & Recruitment')
  AND EXISTS (SELECT 1 FROM levels WHERE name = 'Intermediate (455-650)');

UPDATE questions
SET part_id = COALESCE(part_id, (SELECT id FROM parts WHERE code = 'Part 5')),
    question_type = COALESCE(NULLIF(question_type, ''), 'MCQ'),
    topic_id = COALESCE(topic_id, (SELECT id FROM topics WHERE name = 'Marketing & Sales')),
    level_id = COALESCE(level_id, (SELECT id FROM levels WHERE name = 'Beginner (250-450)'))
WHERE content = 'The company will _____ a new product line next month.'
  AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL)
  AND EXISTS (SELECT 1 FROM parts WHERE code = 'Part 5')
  AND EXISTS (SELECT 1 FROM topics WHERE name = 'Marketing & Sales')
  AND EXISTS (SELECT 1 FROM levels WHERE name = 'Beginner (250-450)');

UPDATE questions
SET part_id = COALESCE(part_id, (SELECT id FROM parts WHERE code = 'Part 5')),
    question_type = COALESCE(NULLIF(question_type, ''), 'MCQ'),
    topic_id = COALESCE(topic_id, (SELECT id FROM topics WHERE name = 'Finance & Accounting')),
    level_id = COALESCE(level_id, (SELECT id FROM levels WHERE name = 'Intermediate (455-650)'))
WHERE content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
  AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL)
  AND EXISTS (SELECT 1 FROM parts WHERE code = 'Part 5')
  AND EXISTS (SELECT 1 FROM topics WHERE name = 'Finance & Accounting')
  AND EXISTS (SELECT 1 FROM levels WHERE name = 'Intermediate (455-650)');

-- 4. Exams (Bo sung De 02 Listening & Reading 44 cau va De 03 Speaking & Writing 10 cau)
INSERT INTO exams (title, description, duration_minutes, is_public)
SELECT 'TOEIC Listening & Reading Practice Set 02', 'Bo de luyen tap day du Part 1 den Part 7 (44 cau chuan muc do 250-900).', 60, TRUE
WHERE NOT EXISTS (SELECT 1 FROM exams WHERE title = 'TOEIC Listening & Reading Practice Set 02');

INSERT INTO exams (title, description, duration_minutes, is_public)
SELECT 'TOEIC Speaking & Writing Practice Set 03', 'Bo de luyen tap 2 ky nang Noi va Viet gom 10 nhiem vu sat de thi ETS.', 45, TRUE
WHERE NOT EXISTS (SELECT 1 FROM exams WHERE title = 'TOEIC Speaking & Writing Practice Set 03');

-- =================================================================================
-- 5. PART 1 - PHOTOGRAPHS (4 cau, co anh minh hoa thuc te /media/toeic/*.svg + transcript)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, audio_url, image_url, topic_id, level_id)
SELECT '[Part 1 - P1.01] Look at the conference room illustration and choose the statement that best describes it.',
       'The colleagues are shaking hands near the entrance.',
       'A woman is pointing at a presentation chart during a meeting.',
       'Everyone has already left the conference room.',
       'The presenter is unplugging a computer monitor.',
       'B', 'Trong hinh minh hoa, nguoi thuyet trinh dang chi tay vao bieu do tang truong trong cuoc hop.',
       'Part 1', (SELECT id FROM parts WHERE code = 'Part 1'), 'MCQ',
       '[Listening Script - Part 1 Q1] Look at the picture showing a meeting room. Listen to the four statements.',
       NULL, '/media/toeic/p1_meeting.svg',
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 1 - P1.01] Look at the conference room illustration and choose the statement that best describes it.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, audio_url, image_url, topic_id, level_id)
SELECT '[Part 1 - P1.02] Look at the distribution center shelves and choose the best description.',
       'Storage boxes are stacked along the warehouse shelves.',
       'A technician is painting the ceiling above the racks.',
       'Delivery vans are parked inside the cafeteria.',
       'All shelves in the warehouse are completely empty.',
       'A', 'Hinh ve nhieu thung hang duoc xep ngay ngan tren cac ke kho.',
       'Part 1', (SELECT id FROM parts WHERE code = 'Part 1'), 'MCQ',
       '[Listening Script - Part 1 Q2] Look at the picture of the warehouse racks.',
       NULL, '/media/toeic/p1_warehouse.svg',
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 1 - P1.02] Look at the distribution center shelves and choose the best description.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, audio_url, image_url, topic_id, level_id)
SELECT '[Part 1 - P1.03] Look at the coffee shop counter illustration and select the correct statement.',
       'Customers are waiting in a line outside on the sidewalk.',
       'A staff member is standing behind an espresso counter.',
       'Dining tables are stacked on top of one another.',
       'The coffee shop is closed with the lights turned off.',
       'B', 'Nhan vien quay pha che dang dung sau quay va may pha ca phe.',
       'Part 1', (SELECT id FROM parts WHERE code = 'Part 1'), 'MCQ',
       '[Listening Script - Part 1 Q3] Look at the picture of the coffee shop counter.',
       NULL, '/media/toeic/p1_cafe.svg',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 1 - P1.03] Look at the coffee shop counter illustration and select the correct statement.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, audio_url, image_url, topic_id, level_id)
SELECT '[Part 1 - P1.04] Look at the airport terminal board scene and pick the accurate description.',
       'Travelers are near a departure board inside a terminal.',
       'A crew member is loading cargo onto a ferry boat.',
       'Passengers are fastening seat belts inside a bus.',
       'Suitcases are lined up outside the airport entrance.',
       'A', 'Hanh khach dang o gan bang thong tin chuyen bay tai nha ga san bay.',
       'Part 1', (SELECT id FROM parts WHERE code = 'Part 1'), 'MCQ',
       '[Listening Script - Part 1 Q4] Look at the airport departures terminal image.',
       NULL, '/media/toeic/p1_airport.svg',
       (SELECT id FROM topics WHERE name = 'Travel & Business Trips'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 1 - P1.04] Look at the airport terminal board scene and pick the accurate description.');

-- =================================================================================
-- 6. PART 2 - QUESTION-RESPONSE (6 cau chuan 3 dap an A, B, C; option_d IS NULL)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 2 - P2.01] Where will the annual budget review take place?',
       'In the third-floor boardroom.',
       'Usually at three thirty every Friday.',
       'No, I have already submitted the report.',
       NULL,
       'A', 'Cau hoi Where hoi dia diem -> In the third-floor boardroom tra loi dung trong tam.',
       'Part 2', (SELECT id FROM parts WHERE code = 'Part 2'), 'MCQ',
       'Audio prompt: Where will the annual budget review take place?',
       (SELECT id FROM topics WHERE name = 'Finance & Accounting'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 2 - P2.01] Where will the annual budget review take place?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 2 - P2.02] Did Ms. Rivera confirm the delivery schedule with the supplier?',
       'Next Tuesday afternoon at the loading dock.',
       'Yes, she emailed their coordinator this morning.',
       'On the second shelf near the shipping area.',
       NULL,
       'B', 'Cau hoi Yes/No Did Ms. Rivera confirm -> Yes, she emailed... khop ngu nghia.',
       'Part 2', (SELECT id FROM parts WHERE code = 'Part 2'), 'MCQ',
       'Audio prompt: Did Ms. Rivera confirm the delivery schedule with the supplier?',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 2 - P2.02] Did Ms. Rivera confirm the delivery schedule with the supplier?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 2 - P2.03] Who is responsible for onboarding the new software engineers?',
       'Human Resources assigned Mr. Chen to lead it.',
       'In the main auditorium downstairs.',
       'About three weeks after the product launch.',
       NULL,
       'A', 'Cau hoi Who tra loi bang nguoi hoac bo phan phu trach (Mr. Chen / HR).',
       'Part 2', (SELECT id FROM parts WHERE code = 'Part 2'), 'MCQ',
       'Audio prompt: Who is responsible for onboarding the new software engineers?',
       (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 2 - P2.03] Who is responsible for onboarding the new software engineers?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 2 - P2.04] Why was the morning flight to Osaka delayed?',
       'Because of heavy fog near the runway.',
       'Gate 14 on the left side.',
       'Yes, please book an aisle seat for me.',
       NULL,
       'A', 'Cau hoi Why duoc tra loi bang nguyen nhan voi Because of.',
       'Part 2', (SELECT id FROM parts WHERE code = 'Part 2'), 'MCQ',
       'Audio prompt: Why was the morning flight to Osaka delayed?',
       (SELECT id FROM topics WHERE name = 'Travel & Business Trips'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 2 - P2.04] Why was the morning flight to Osaka delayed?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 2 - P2.05] Would you prefer to meet online or in person tomorrow?',
       'Yesterday at the downtown branch.',
       'An online video call would save travel time.',
       'Yes, I brought the printed agenda.',
       NULL,
       'B', 'Cau hoi lua chon A or B -> chon mot trong hai phuong an va giai thich ngan gon.',
       'Part 2', (SELECT id FROM parts WHERE code = 'Part 2'), 'MCQ',
       'Audio prompt: Would you prefer to meet online or in person tomorrow?',
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 2 - P2.05] Would you prefer to meet online or in person tomorrow?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 2 - P2.06] Have the quarterly sales figures been verified yet?',
       'The accounting team is still reviewing page four.',
       'For twenty percent off on all items.',
       'To the regional distribution center.',
       NULL,
       'A', 'Dang tra loi gian tiep (indirect response) thuong gap trong TOEIC Part 2: doi ke toan van dang ra soat.',
       'Part 2', (SELECT id FROM parts WHERE code = 'Part 2'), 'MCQ',
       'Audio prompt: Have the quarterly sales figures been verified yet?',
       (SELECT id FROM topics WHERE name = 'Finance & Accounting'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 2 - P2.06] Have the quarterly sales figures been verified yet?');

-- =================================================================================
-- 7. PART 3 - CONVERSATIONS (6 cau: 2 hoi thoai x 3 cau)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 3 - P3.01] Why was the accounting software update postponed?',
       'A compatibility issue occurred with the payroll module.',
       'Several employees forgot their system passwords.',
       'The office building lost electrical power.',
       'The software license expired last month.',
       'A', 'David noi ro IT team gap van de tuong thich voi payroll module.',
       'Part 3', (SELECT id FROM parts WHERE code = 'Part 3'), 'MCQ',
       '[Conversation 1]\nWoman: Hi David, did the IT team finish updating the accounting software?\nMan: Not yet. They ran into a compatibility issue with the payroll module, so they rescheduled the rollout for Friday evening after 6 P.M.\nWoman: That works well. I will send an announcement to all department heads so nobody leaves critical reports unsaved.',
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 3 - P3.01] Why was the accounting software update postponed?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 3 - P3.02] When will the system rollout now take place?',
       'Monday morning before business hours',
       'Wednesday noon during lunch break',
       'Friday evening after 6 P.M.',
       'Sunday afternoon',
       'C', 'Nguoi dan ong cho biet ke hoach doi sang thu Sau sau 6 gio chieu.',
       'Part 3', (SELECT id FROM parts WHERE code = 'Part 3'), 'MCQ',
       '[Conversation 1]\nWoman: Hi David, did the IT team finish updating the accounting software?\nMan: Not yet. They ran into a compatibility issue with the payroll module, so they rescheduled the rollout for Friday evening after 6 P.M.\nWoman: That works well. I will send an announcement to all department heads so nobody leaves critical reports unsaved.',
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 3 - P3.02] When will the system rollout now take place?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 3 - P3.03] What will the woman do next?',
       'Install the payroll module herself',
       'Notify department heads to save critical reports',
       'Cancel all Friday client meetings',
       'Contact an external hardware vendor',
       'B', 'Co ay noi se gui thong bao den cac truong bo phan de luu bao cao quan trong.',
       'Part 3', (SELECT id FROM parts WHERE code = 'Part 3'), 'MCQ',
       '[Conversation 1]\nWoman: Hi David, did the IT team finish updating the accounting software?\nMan: Not yet. They ran into a compatibility issue with the payroll module, so they rescheduled the rollout for Friday evening after 6 P.M.\nWoman: That works well. I will send an announcement to all department heads so nobody leaves critical reports unsaved.',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 3 - P3.03] What will the woman do next?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 3 - P3.04] What problem does the hotel guest mention?',
       'The room key card stops working repeatedly.',
       'The conference projector cable is missing.',
       'His reservation dates were entered incorrectly.',
       'The complimentary breakfast buffet closed early.',
       'C', 'Khach phan nan dat phong bi ghi sai ngay den va ngay tra phong.',
       'Part 3', (SELECT id FROM parts WHERE code = 'Part 3'), 'MCQ',
       '[Conversation 2]\nMan: Good afternoon. I booked a deluxe room under the name Daniel Park for June 12 through June 15, but my confirmation email shows checkout on June 14.\nWoman: Let me check our system right away, Mr. Park. You are right, there was a clerical error. I can extend your stay through June 15 at the same corporate rate.\nMan: Thank you very much. Could you also print a copy of the updated receipt for my expense report?',
       (SELECT id FROM topics WHERE name = 'Travel & Business Trips'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 3 - P3.04] What problem does the hotel guest mention?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 3 - P3.05] How does the receptionist resolve the issue?',
       'She upgrades the guest to a penthouse free of charge.',
       'She extends the booking through June 15 at the corporate rate.',
       'She refunds half of the hotel reservation fee.',
       'She transfers the reservation to another downtown hotel.',
       'B', 'Le tan gia han phong den 15/6 voi dung muc gia doanh nghiep.',
       'Part 3', (SELECT id FROM parts WHERE code = 'Part 3'), 'MCQ',
       '[Conversation 2]\nMan: Good afternoon. I booked a deluxe room under the name Daniel Park for June 12 through June 15, but my confirmation email shows checkout on June 14.\nWoman: Let me check our system right away, Mr. Park. You are right, there was a clerical error. I can extend your stay through June 15 at the same corporate rate.\nMan: Thank you very much. Could you also print a copy of the updated receipt for my expense report?',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 3 - P3.05] How does the receptionist resolve the issue?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 3 - P3.06] Why does Mr. Park request a printed receipt?',
       'To apply for a frequent-guest discount card',
       'To verify his credit card limit',
       'To submit it with his expense report',
       'To pick up luggage from airport storage',
       'C', 'Ong Park xin hoa don in de nop cho bao cao cong tac phi (expense report).',
       'Part 3', (SELECT id FROM parts WHERE code = 'Part 3'), 'MCQ',
       '[Conversation 2]\nMan: Good afternoon. I booked a deluxe room under the name Daniel Park for June 12 through June 15, but my confirmation email shows checkout on June 14.\nWoman: Let me check our system right away, Mr. Park. You are right, there was a clerical error. I can extend your stay through June 15 at the same corporate rate.\nMan: Thank you very much. Could you also print a copy of the updated receipt for my expense report?',
       (SELECT id FROM topics WHERE name = 'Finance & Accounting'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 3 - P3.06] Why does Mr. Park request a printed receipt?');

-- =================================================================================
-- 8. PART 4 - SHORT TALKS (6 cau: 2 bai noi x 3 cau)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 4 - P4.01] Where is this announcement most likely being made?',
       'Inside a shopping mall',
       'At a train station',
       'In a hospital clinic',
       'At a university library',
       'A', 'Thong bao chao khach cua Harborview Mall shoppers -> trong trung tam thuong mai.',
       'Part 4', (SELECT id FROM parts WHERE code = 'Part 4'), 'MCQ',
       '[Short Talk 1]\nAttention Harborview Mall shoppers. Due to scheduled maintenance on our central escalators, access to the third-floor food court has been redirected to the east-wing elevators until 2 P.M. today. We apologize for any inconvenience and remind guests that complimentary beverages are available at the welcome desk on the ground floor.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 4 - P4.01] Where is this announcement most likely being made?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 4 - P4.02] How can visitors reach the third-floor food court until 2 P.M.?',
       'By using the central escalators',
       'By taking the east-wing elevators',
       'By walking through the parking garage',
       'By waiting at the west entrance stairs',
       'B', 'Thang cuon trung tam dang bao tri nen khach di thang may canh dong (east-wing elevators).',
       'Part 4', (SELECT id FROM parts WHERE code = 'Part 4'), 'MCQ',
       '[Short Talk 1]\nAttention Harborview Mall shoppers. Due to scheduled maintenance on our central escalators, access to the third-floor food court has been redirected to the east-wing elevators until 2 P.M. today. We apologize for any inconvenience and remind guests that complimentary beverages are available at the welcome desk on the ground floor.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 4 - P4.02] How can visitors reach the third-floor food court until 2 P.M.?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 4 - P4.03] What is offered for free on the ground floor?',
       'Parking vouchers',
       'Shopping bags',
       'Complimentary beverages',
       'Gift wrapping service',
       'C', 'Complimentary beverages dong nghia voi do uong mien phi.',
       'Part 4', (SELECT id FROM parts WHERE code = 'Part 4'), 'MCQ',
       '[Short Talk 1]\nAttention Harborview Mall shoppers. Due to scheduled maintenance on our central escalators, access to the third-floor food court has been redirected to the east-wing elevators until 2 P.M. today. We apologize for any inconvenience and remind guests that complimentary beverages are available at the welcome desk on the ground floor.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 4 - P4.03] What is offered for free on the ground floor?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 4 - P4.04] Who is most likely listening to this voicemail message?',
       'A delivery driver',
       'A catering manager',
       'An office architect',
       'A radio host',
       'B', 'Noi dung goi cho Hannah ve thuc don an trua, so khach an chay va mon khai vi cho su kien.',
       'Part 4', (SELECT id FROM parts WHERE code = 'Part 4'), 'MCQ',
       '[Short Talk 2]\nHello Hannah, this is Brian from Apex Consulting calling about Thursday''s regional workshop. Our final registration count increased from 45 to 60 attendees, and eight guests requested vegetarian meal options. Please let me know if your kitchen can adjust the lunch order and still deliver to Room 402 by 11:45 A.M.',
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 4 - P4.04] Who is most likely listening to this voicemail message?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 4 - P4.05] How many total attendees are expected at Thursday''s workshop?',
       '8',
       '45',
       '60',
       '68',
       'C', 'So nguoi dang ky cuoi cung tang tu 45 len 60 nguoi (trong do co 8 nguoi an chay).',
       'Part 4', (SELECT id FROM parts WHERE code = 'Part 4'), 'MCQ',
       '[Short Talk 2]\nHello Hannah, this is Brian from Apex Consulting calling about Thursday''s regional workshop. Our final registration count increased from 45 to 60 attendees, and eight guests requested vegetarian meal options. Please let me know if your kitchen can adjust the lunch order and still deliver to Room 402 by 11:45 A.M.',
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 4 - P4.05] How many total attendees are expected at Thursday''s workshop?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 4 - P4.06] What does Brian ask Hannah to confirm?',
       'The room number of the workshop',
       'Whether the revised lunch order can arrive by 11:45 A.M.',
       'The total cost of rental chairs',
       'Whether the workshop can move to Friday',
       'B', 'Brian hoi lieu bep co the dieu chinh don an trua va giao truoc 11:45 A.M. khong.',
       'Part 4', (SELECT id FROM parts WHERE code = 'Part 4'), 'MCQ',
       '[Short Talk 2]\nHello Hannah, this is Brian from Apex Consulting calling about Thursday''s regional workshop. Our final registration count increased from 45 to 60 attendees, and eight guests requested vegetarian meal options. Please let me know if your kitchen can adjust the lunch order and still deliver to Room 402 by 11:45 A.M.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 4 - P4.06] What does Brian ask Hannah to confirm?');

-- =================================================================================
-- 9. PART 5 - INCOMPLETE SENTENCES (10 cau moi + 2 cau co san o De 01 = 12 cau Part 5)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'All expense reimbursement claims must be submitted _____ the fifteenth day of each month.',
       'by', 'with', 'until', 'between',
       'A', 'by + moc thoi gian = truoc hoac dung han chot.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Finance & Accounting'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'All expense reimbursement claims must be submitted _____ the fifteenth day of each month.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'The marketing director spoke _____ about the upcoming regional product campaign.',
       'enthusiast', 'enthusiastic', 'enthusiastically', 'enthusiasm',
       'C', 'Can trang tu (enthusiastically) de bo nghia cho dong tu spoke.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Marketing & Sales'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'The marketing director spoke _____ about the upcoming regional product campaign.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT '_____ the heavy rain, over three hundred guests attended the grand opening ceremony.',
       'Although', 'Despite', 'Because', 'However',
       'B', 'Despite + cum danh tu (the heavy rain); Although/Because theo sau la menh de.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '_____ the heavy rain, over three hundred guests attended the grand opening ceremony.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'Applicants are advised to bring two copies of _____ resume to the interview.',
       'they', 'them', 'their', 'theirs',
       'C', 'Truoc danh tu resume can tinh tu so huu their.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'Applicants are advised to bring two copies of _____ resume to the interview.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'Once the new assembly line becomes fully _____, daily output will rise by thirty percent.',
       'operate', 'operational', 'operationally', 'operator',
       'B', 'Sau lien dong tu become can tinh tu (operational = di vao hoat dong).',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'Once the new assembly line becomes fully _____, daily output will rise by thirty percent.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'Neither the branch manager nor the regional supervisors _____ notified about the policy revision.',
       'was', 'were', 'has', 'is',
       'B', 'Cau truc Neither A nor B chia dong tu theo danh tu gan nhat (supervisors - so nhieu) o bi dong qua khu: were.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'Neither the branch manager nor the regional supervisors _____ notified about the policy revision.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'Should you require any further _____, please contact our technical support hotline.',
       'assist', 'assistant', 'assistance', 'assisted',
       'C', 'Sau further can danh tu khong dem duoc assistance (su ho tro).',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'Should you require any further _____, please contact our technical support hotline.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'Greenway Logistics offers express shipping services that are significantly faster _____ traditional freight.',
       'as', 'than', 'from', 'over',
       'B', 'So sanh hon faster di voi lien tu than.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Travel & Business Trips'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'Greenway Logistics offers express shipping services that are significantly faster _____ traditional freight.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'Employees who wish to enroll in the leadership seminar must register no _____ than May 10.',
       'late', 'later', 'latest', 'lately',
       'B', 'Cum co dinh no later than + ngay = cham nhat la.',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'Employees who wish to enroll in the leadership seminar must register no _____ than May 10.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id)
SELECT 'By the time the external auditors arrive tomorrow morning, our finance team _____ the balance sheets.',
       'finalizes', 'will have finalized', 'was finalizing', 'finalized',
       'B', 'Menh de thoi gian By the time + hien tai don -> menh de chinh dung tuong lai hoan thanh (will have + V3).',
       'Part 5', (SELECT id FROM parts WHERE code = 'Part 5'), 'MCQ',
       (SELECT id FROM topics WHERE name = 'Finance & Accounting'),
       (SELECT id FROM levels WHERE name = 'Advanced (855-990)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = 'By the time the external auditors arrive tomorrow morning, our finance team _____ the balance sheets.');

-- =================================================================================
-- 10. PART 6 - TEXT COMPLETION (4 cau: 2 doan x 2 cho trong)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 6 - P6.01] Choose the best option for blank (1) in the internal office memo.',
       'renovate', 'renovating', 'renovation', 'renovated',
       'C', 'Sau mao tu The va truoc of can danh tu: The renovation of.',
       'Part 6', (SELECT id FROM parts WHERE code = 'Part 6'), 'MCQ',
       '[Memo - Facilities Update]\nTo: All Headquarters Staff\nThe [1] _____ of the fourth-floor cafeteria will begin next Monday and conclude within two weeks. During this period, temporary dining stations will operate on the ground floor patio. [2] _____, all microwave ovens and coffee machines will remain accessible near the west lounge.',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 6 - P6.01] Choose the best option for blank (1) in the internal office memo.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 6 - P6.02] Choose the best transition for blank (2) in the internal office memo.',
       'In addition', 'Otherwise', 'Nevertheless', 'Instead of',
       'A', 'Bo sung them tien ich cho nhan vien trong thoi gian sua chua -> In addition (Ngoai ra).',
       'Part 6', (SELECT id FROM parts WHERE code = 'Part 6'), 'MCQ',
       '[Memo - Facilities Update]\nTo: All Headquarters Staff\nThe [1] _____ of the fourth-floor cafeteria will begin next Monday and conclude within two weeks. During this period, temporary dining stations will operate on the ground floor patio. [2] _____, all microwave ovens and coffee machines will remain accessible near the west lounge.',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 6 - P6.02] Choose the best transition for blank (2) in the internal office memo.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 6 - P6.03] Choose the best sentence/phrase for blank (1) in the customer notice email.',
       'Your order has already been shipped via air courier.',
       'Please pay your annual utility bill today.',
       'We apologize for closing our flagship store permanently.',
       'The interview schedule will be announced next quarter.',
       'A', 'Ngu canh thong bao don hang #5821 da duoc dong goi va van chuyen qua duong hang khong.',
       'Part 6', (SELECT id FROM parts WHERE code = 'Part 6'), 'MCQ',
       '[Email - Order Dispatch Confirmation]\nDear Ms. Sato,\nThank you for shopping with BrightOffice Supplies. [1] _____ You can track the parcel online using code TRK-99402. Should the package arrive damaged, please submit photos to our support portal within [2] _____ days of receipt.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 6 - P6.03] Choose the best sentence/phrase for blank (1) in the customer notice email.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 6 - P6.04] Choose the appropriate word for blank (2) in the customer notice email.',
       'seven', 'seventh', 'sevens', 'sevenths',
       'A', 'Truoc danh tu so nhieu days can so dem (seven days).',
       'Part 6', (SELECT id FROM parts WHERE code = 'Part 6'), 'MCQ',
       '[Email - Order Dispatch Confirmation]\nDear Ms. Sato,\nThank you for shopping with BrightOffice Supplies. [1] _____ You can track the parcel online using code TRK-99402. Should the package arrive damaged, please submit photos to our support portal within [2] _____ days of receipt.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 6 - P6.04] Choose the appropriate word for blank (2) in the customer notice email.');

-- =================================================================================
-- 11. PART 7 - READING COMPREHENSION (8 cau: 2 bai doc hieu x 4 cau)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.01] What is the main purpose of the notice from Veridian Tech?',
       'To announce an upcoming software training workshop',
       'To recruit external IT security consultants',
       'To promote a new line of ergonomic chairs',
       'To postpone the year-end financial audit',
       'A', 'Thong bao moi nhan vien tham du buoi dao tao phan mem quan ly du an moi (TaskFlow Pro).',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Company Notice - Veridian Tech]\nEffective August 1, all project teams will transition from legacy spreadsheets to TaskFlow Pro for milestone tracking. To ensure a smooth rollout, the Learning & Development team is hosting three mandatory 90-minute training sessions on July 24, July 26, and July 29 in Training Room B. Employees must enroll in one session via the intranet portal before July 19. Team leads who complete an extra administrator module will receive access rights to create custom project templates.',
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.01] What is the main purpose of the notice from Veridian Tech?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.02] By when must employees sign up for a session?',
       'July 19',
       'July 24',
       'July 29',
       'August 1',
       'A', 'Doan van ghi ro: Employees must enroll in one session via the intranet portal before July 19.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Company Notice - Veridian Tech]\nEffective August 1, all project teams will transition from legacy spreadsheets to TaskFlow Pro for milestone tracking. To ensure a smooth rollout, the Learning & Development team is hosting three mandatory 90-minute training sessions on July 24, July 26, and July 29 in Training Room B. Employees must enroll in one session via the intranet portal before July 19. Team leads who complete an extra administrator module will receive access rights to create custom project templates.',
       (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.02] By when must employees sign up for a session?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.03] Who is eligible to create custom project templates in TaskFlow Pro?',
       'Temporary interns in Marketing',
       'Team leads who finish an additional administrator module',
       'All staff attending the July 24 session',
       'IT helpdesk contractors',
       'B', 'Team leads who complete an extra administrator module will receive access rights to create custom project templates.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Company Notice - Veridian Tech]\nEffective August 1, all project teams will transition from legacy spreadsheets to TaskFlow Pro for milestone tracking. To ensure a smooth rollout, the Learning & Development team is hosting three mandatory 90-minute training sessions on July 24, July 26, and July 29 in Training Room B. Employees must enroll in one session via the intranet portal before July 19. Team leads who complete an extra administrator module will receive access rights to create custom project templates.',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.03] Who is eligible to create custom project templates in TaskFlow Pro?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.04] What does TaskFlow Pro replace starting August 1?',
       'Printed attendance sheets',
       'Legacy spreadsheets',
       'Audio conferencing phones',
       'Customer support tickets',
       'B', 'Doan dau neu ro transition from legacy spreadsheets to TaskFlow Pro.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Company Notice - Veridian Tech]\nEffective August 1, all project teams will transition from legacy spreadsheets to TaskFlow Pro for milestone tracking. To ensure a smooth rollout, the Learning & Development team is hosting three mandatory 90-minute training sessions on July 24, July 26, and July 29 in Training Room B. Employees must enroll in one session via the intranet portal before July 19. Team leads who complete an extra administrator module will receive access rights to create custom project templates.',
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.04] What does TaskFlow Pro replace starting August 1?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.05] Why did Oakridge Roasters issue the press release?',
       'To report quarterly coffee bean harvest losses',
       'To announce the opening of a flagship store and zero-waste packaging program',
       'To recall faulty espresso machines sold last winter',
       'To seek investors for overseas franchise expansion',
       'B', 'Thong cao bao chi gioi thieu cua hang moi o Seattle va chuong trinh bao bi tai che.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Press Release - Oakridge Roasters]\nSEATTLE — Specialty coffee company Oakridge Roasters will open its newest flagship cafe on Pine Street on October 15. Unlike earlier outlets, the Pine Street location will showcase a zero-waste packaging bar where customers who bring reusable tumblers receive a fifteen-percent discount on every beverage. Additionally, Oakridge is partnering with local urban farms to compost all used coffee grounds from its three Seattle branches. Grand opening visitors between 8 A.M. and 11 A.M. can sample two seasonal blends free of charge.',
       (SELECT id FROM topics WHERE name = 'Marketing & Sales'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.05] Why did Oakridge Roasters issue the press release?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.06] How can customers qualify for a 15-percent beverage discount?',
       'By ordering online through the mobile app',
       'By bringing their own reusable tumblers',
       'By purchasing two bags of roasted beans',
       'By visiting after 2 P.M. on weekdays',
       'B', 'Customers who bring reusable tumblers receive a fifteen-percent discount on every beverage.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Press Release - Oakridge Roasters]\nSEATTLE — Specialty coffee company Oakridge Roasters will open its newest flagship cafe on Pine Street on October 15. Unlike earlier outlets, the Pine Street location will showcase a zero-waste packaging bar where customers who bring reusable tumblers receive a fifteen-percent discount on every beverage. Additionally, Oakridge is partnering with local urban farms to compost all used coffee grounds from its three Seattle branches. Grand opening visitors between 8 A.M. and 11 A.M. can sample two seasonal blends free of charge.',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.06] How can customers qualify for a 15-percent beverage discount?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.07] How will Oakridge handle used coffee grounds across its Seattle branches?',
       'Export them as industrial fuel',
       'Partner with local urban farms to compost them',
       'Dispose of them in municipal landfills',
       'Sell them in small garden kits at the checkout counter',
       'B', 'Partnering with local urban farms to compost all used coffee grounds.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Press Release - Oakridge Roasters]\nSEATTLE — Specialty coffee company Oakridge Roasters will open its newest flagship cafe on Pine Street on October 15. Unlike earlier outlets, the Pine Street location will showcase a zero-waste packaging bar where customers who bring reusable tumblers receive a fifteen-percent discount on every beverage. Additionally, Oakridge is partnering with local urban farms to compost all used coffee grounds from its three Seattle branches. Grand opening visitors between 8 A.M. and 11 A.M. can sample two seasonal blends free of charge.',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Advanced (855-990)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.07] How will Oakridge handle used coffee grounds across its Seattle branches?');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, topic_id, level_id)
SELECT '[Part 7 - P7.08] What perk is offered on October 15 between 8 A.M. and 11 A.M.?',
       'Free samples of two seasonal coffee blends',
       'Free reusable ceramic mugs',
       'Live acoustic music performances',
       'Half-price pastries with any tea order',
       'A', 'Grand opening visitors between 8 A.M. and 11 A.M. can sample two seasonal blends free of charge.',
       'Part 7', (SELECT id FROM parts WHERE code = 'Part 7'), 'MCQ',
       '[Press Release - Oakridge Roasters]\nSEATTLE — Specialty coffee company Oakridge Roasters will open its newest flagship cafe on Pine Street on October 15. Unlike earlier outlets, the Pine Street location will showcase a zero-waste packaging bar where customers who bring reusable tumblers receive a fifteen-percent discount on every beverage. Additionally, Oakridge is partnering with local urban farms to compost all used coffee grounds from its three Seattle branches. Grand opening visitors between 8 A.M. and 11 A.M. can sample two seasonal blends free of charge.',
       (SELECT id FROM topics WHERE name = 'Marketing & Sales'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Part 7 - P7.08] What perk is offered on October 15 between 8 A.M. and 11 A.M.?');

-- =================================================================================
-- 12. SPEAKING TASKS (5 nhiem vu chuan TOEIC Speaking)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Speaking Q1-Q2 - Read a text aloud] Please read the following public transit announcement clearly and naturally.',
       'Sample: Maintain steady pacing around announcements, pause at commas, and emphasize departure gate numbers.',
       'Time: Prep 45s | Read 45s',
       'Requirements: Clear pronunciation, natural intonation, steady rhythm.',
       NULL,
       NULL,
       'Chu y ngat nhip o dau phay, nhan am cac tu khoa chi thoi gian va dia diem.',
       'Speaking', (SELECT id FROM parts WHERE code = 'Speaking'), 'SPEAKING',
       'Good morning, commuters. Express Train 208 to Central Station will depart from Platform 4 in ten minutes. Passengers holding monthly passes may proceed directly to the boarding gates, while single-trip ticket holders are reminded to validate their cards at the green kiosks near the entrance.',
       'Maintain clear stress on numbers (Train 208, Platform 4, ten minutes) and pause cleanly before "while single-trip ticket holders...".',
       'Prep: 45s | Response: 45s',
       'pronunciation, intonation, train numbers, clear phrasing',
       NULL,
       (SELECT id FROM topics WHERE name = 'Travel & Business Trips'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Speaking Q1-Q2 - Read a text aloud] Please read the following public transit announcement clearly and naturally.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Speaking Q3-Q4 - Describe a picture] Describe the workplace illustration shown below in as much detail as you can.',
       'Sample: This scene illustrates a modern office workspace where an employee is working on a laptop beside a sunny window...',
       'Time: Prep 45s | Speak 30s',
       'Requirements: Mention overall setting, main person/objects, spatial details, and atmosphere.',
       NULL,
       NULL,
       'Mo ta theo thu tu: tong quan boi canh -> nguoi va vat chinh -> chi tiet xung quanh -> cam nhan khong gian.',
       'Speaking', (SELECT id FROM parts WHERE code = 'Speaking'), 'SPEAKING',
       NULL,
       'This image shows a bright, well-organized office workspace. In the center, an employee is seated at a wooden desk working on a laptop computer. Beside the desk, there is a small green folder or binder, and a large window behind lets in natural daylight. Overall, the atmosphere looks calm and productive.',
       'Prep: 45s | Response: 30s',
       'workspace, wooden desk, laptop, daylight, productive atmosphere',
       '/media/toeic/sw_office_desk.svg',
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Speaking Q3-Q4 - Describe a picture] Describe the workplace illustration shown below in as much detail as you can.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Speaking Q5-Q7 - Respond to questions] Describe one software tool you rely on for work or study and explain why it helps you stay organized.',
       'Sample: I regularly use a digital task board because it lets me prioritize deadlines and collaborate cleanly...',
       'Time: Prep 3s | Speak 30s',
       'Requirements: Give 1 clear example + 2 supporting reasons within 30 seconds.',
       NULL,
       NULL,
       'Tra loi truc tiep ten cong cu ngay cau dau, sau do neu 2 ly do cu the.',
       'Speaking', (SELECT id FROM parts WHERE code = 'Speaking'), 'SPEAKING',
       'Context: A technology researcher is interviewing professionals about productivity software.',
       'One tool I rely on every day is a shared calendar and task manager. First, it sends automatic reminders before deadlines so I never miss meetings. Second, my teammates can check my schedule instantly without exchanging dozens of emails.',
       'Prep: 3s | Response: 30s',
       'productivity tool, reminders, deadlines, team collaboration',
       NULL,
       (SELECT id FROM topics WHERE name = 'Technology & Manufacturing'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Speaking Q5-Q7 - Respond to questions] Describe one software tool you rely on for work or study and explain why it helps you stay organized.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Speaking Q8-Q10 - Respond using information provided] A colleague calls to ask about the morning keynote schedule. Respond using the conference schedule below.',
       'Sample: Actually, the opening keynote starts at 9:15 A.M. in Hall A, not 8:30 A.M., and Dr. Linh Tran is speaking...',
       'Time: Prep 45s | Speak 30s',
       'Requirements: Correct inaccurate details politely and state exact times, speaker names, and room.',
       NULL,
       NULL,
       'Kiem tra dung gio, ten dien gia va phong trong lich trinh cung cap.',
       'Speaking', (SELECT id FROM parts WHERE code = 'Speaking'), 'SPEAKING',
       '[Annual FinTech Summit Schedule - May 22]\n08:30-09:15 A.M. Registration & Coffee (Lobby)\n09:15-10:15 A.M. Opening Keynote: Digital Banking Trends - Dr. Linh Tran (Hall A)\n10:30-11:45 A.M. Panel: Risk & Compliance - Room 204',
       'To clarify, registration opens at 8:30 A.M. in the lobby, while Dr. Linh Tran''s Opening Keynote begins at 9:15 A.M. in Hall A. After that, the Risk & Compliance panel runs from 10:30 to 11:45 in Room 204.',
       'Prep: 45s | Response: 30s',
       'schedule clarification, 9:15 A.M., Hall A, Dr. Linh Tran',
       NULL,
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Speaking Q8-Q10 - Respond using information provided] A colleague calls to ask about the morning keynote schedule. Respond using the conference schedule below.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Speaking Q11 - Express an opinion] Do you agree or disagree that companies should offer flexible remote work options at least two days a week? Support your opinion.',
       'Sample: I strongly agree because hybrid schedules reduce commuting fatigue and raise focus for independent tasks...',
       'Time: Prep 45s | Speak 60s',
       'Requirements: State a clear position, provide 2 detailed reasons/examples, and conclude concisely.',
       NULL,
       NULL,
       'Cau truc chuan 60s: Opinion -> Reason 1 + Example -> Reason 2 + Example -> Short conclusion.',
       'Speaking', (SELECT id FROM parts WHERE code = 'Speaking'), 'SPEAKING',
       NULL,
       'I strongly agree that offering remote work two days a week benefits both employees and employers. First, cutting out long daily commutes saves energy and improves work-life balance, which leads to higher employee retention. Second, quiet tasks such as coding or report analysis are often finished faster at home without office interruptions, while in-office days remain great for team collaboration.',
       'Prep: 45s | Response: 60s',
       'remote work, hybrid policy, retention, focus, collaboration',
       NULL,
       (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment'),
       (SELECT id FROM levels WHERE name = 'Advanced (855-990)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Speaking Q11 - Express an opinion] Do you agree or disagree that companies should offer flexible remote work options at least two days a week? Support your opinion.');

-- =================================================================================
-- 13. WRITING TASKS (5 nhiem vu chuan TOEIC Writing)
-- =================================================================================
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Writing Q1 - Picture Sentence] Write ONE grammatically correct sentence based on the meeting picture using BOTH keywords: "chart" and "meeting".',
       'Sample: A presenter is pointing at a rising chart during the quarterly team meeting.',
       'Time: Recommended 2 mins',
       'Requirements: Use both "chart" and "meeting" in one complete sentence matching the picture.',
       NULL,
       NULL,
       'Dung dung ca 2 tu khoa va dam bao ngu phap hoan chinh (S + V + ...).',
       'Writing', (SELECT id FROM parts WHERE code = 'Writing'), 'WRITING',
       NULL,
       'A team member is explaining a performance chart to a colleague during an afternoon meeting.',
       'Recommended: 2 minutes (1 sentence)',
       'chart, meeting',
       '/media/toeic/p1_meeting.svg',
       (SELECT id FROM topics WHERE name = 'Meetings & Conferences'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Writing Q1 - Picture Sentence] Write ONE grammatically correct sentence based on the meeting picture using BOTH keywords: "chart" and "meeting".');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Writing Q2 - Picture Sentence] Write ONE grammatically correct sentence based on the coffee shop picture using BOTH keywords: "behind" and "counter".',
       'Sample: An employee wearing a green shirt is standing behind the coffee counter.',
       'Time: Recommended 2 mins',
       'Requirements: Use both "behind" and "counter" accurately in one complete sentence.',
       NULL,
       NULL,
       'Kiem tra dung chinh ta va vi tri gioi tu "behind" + danh tu "counter".',
       'Writing', (SELECT id FROM parts WHERE code = 'Writing'), 'WRITING',
       NULL,
       'A friendly barista is preparing drinks behind the wooden counter near an espresso machine.',
       'Recommended: 2 minutes (1 sentence)',
       'behind, counter',
       '/media/toeic/p1_cafe.svg',
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Beginner (250-450)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Writing Q2 - Picture Sentence] Write ONE grammatically correct sentence based on the coffee shop picture using BOTH keywords: "behind" and "counter".');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Writing Q6 - Respond to Email] Read the HR training inquiry below and write a response asking TWO questions and giving ONE scheduling suggestion.',
       'Sample: Dear Ms. Nguyen, Thank you for arranging the Excel analytics workshop. Could you clarify...',
       'Time: 10 minutes',
       'Requirements: Ask 2 relevant questions + suggest 1 training slot politely.',
       NULL,
       NULL,
       'Phai dap ung du 3 yeu cau: hoi 2 cau hoi va de xuat 1 khung thoi gian.',
       'Writing', (SELECT id FROM parts WHERE code = 'Writing'), 'WRITING',
       'From: Lan Nguyen <hr-training@company.com>\nSubject: Upcoming Data Analytics Workshop\nWe are planning an intermediate Excel & Data Reporting workshop for the Finance and Marketing teams next month. Please let us know any topics or schedule preferences you may have.',
       'Dear Ms. Nguyen, Thank you for organizing the upcoming Data Analytics workshop. Before finalizing attendance, could you let me know whether laptops will be provided in the training room? Also, will participants receive practice spreadsheets in advance? Regarding timing, Tuesday afternoon from 2 P.M. to 4 P.M. works best for our Marketing team. Best regards.',
       '10 minutes (Email response)',
       'two questions, one suggestion, polite tone, email format',
       NULL,
       (SELECT id FROM topics WHERE name = 'Human Resources & Recruitment'),
       (SELECT id FROM levels WHERE name = 'Intermediate (455-650)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Writing Q6 - Respond to Email] Read the HR training inquiry below and write a response asking TWO questions and giving ONE scheduling suggestion.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Writing Q7 - Respond to Customer Complaint] Read the client email about a delayed shipment and write a professional apology offering TWO solutions.',
       'Sample: Dear Mr. Foster, Please accept our sincere apologies for the two-day delay on Invoice #4418...',
       'Time: 10 minutes',
       'Requirements: Acknowledge error, apologize professionally, and offer 2 practical remedies.',
       NULL,
       NULL,
       'Giu giong dieu chuyen nghiep, nhan trach nhiem va dua ra 2 giai phap cu the.',
       'Writing', (SELECT id FROM parts WHERE code = 'Writing'), 'WRITING',
       'From: Arthur Foster <afoster@clientcorp.com>\nSubject: Urgent Delay on Order #4418\nOur event begins Friday morning, yet tracking indicates our printed banners will not arrive until Monday. Please advise how your company can resolve this immediately.',
       'Dear Mr. Foster, Please accept our sincere apologies for the unexpected delay affecting Order #4418. To ensure your Friday event proceeds smoothly, we can upgrade your shipment to overnight air express at our expense so it arrives by 9 A.M. Thursday. Alternatively, our local partner print shop can produce an emergency backup set for same-day pickup. Please reply with your preferred option so we can act right away. Sincerely.',
       '10 minutes (Email response)',
       'apology, order #4418, two solutions, urgent tone',
       NULL,
       (SELECT id FROM topics WHERE name = 'Customer Service & Orders'),
       (SELECT id FROM levels WHERE name = 'Upper-Intermediate (655-850)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Writing Q7 - Respond to Customer Complaint] Read the client email about a delayed shipment and write a professional apology offering TWO solutions.');

INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, passage_text, sample_answer, time_note, keywords, image_url, topic_id, level_id)
SELECT '[Writing Q8 - Opinion Essay] Write a structured 250-300 word essay discussing whether continuous online learning programs should be mandatory for full-time employees.',
       'Sample: Continuous professional development plays a vital role in fast-changing industries...',
       'Time: 30 minutes',
       'Requirements: Clear thesis, balanced reasoning/examples, coherent paragraphs, and strong conclusion.',
       NULL,
       NULL,
       'Bai luan 4 doan chuan TOEIC Writing Q8: Introduction -> Body 1 -> Body 2 -> Conclusion.',
       'Writing', (SELECT id FROM parts WHERE code = 'Writing'), 'WRITING',
       'Topic Prompt: Some employers require full-time staff to complete a set number of online training hours each year, while others make learning programs completely optional. Which approach is better for modern organizations? Support your opinion with reasons and examples.',
       'In rapidly evolving workplaces, requiring structured online training programs offers substantial advantages for both employees and organizations. First, mandatory learning keeps teams updated on cybersecurity, compliance, and new productivity software, preventing costly mistakes. Second, interactive digital modules allow staff to learn at their own pace alongside daily duties, making skill growth equitable across departments. Although critics worry about time pressure, employers can solve this by allocating dedicated weekly study hours during regular workdays. Therefore, structured yet well-supported training requirements create a more resilient workforce.',
       '30 minutes (250-300 words)',
       'thesis, structured paragraphs, examples, formal connectors',
       NULL,
       (SELECT id FROM topics WHERE name = 'Office & Business Operations'),
       (SELECT id FROM levels WHERE name = 'Advanced (855-990)')
WHERE NOT EXISTS (SELECT 1 FROM questions WHERE content = '[Writing Q8 - Opinion Essay] Write a structured 250-300 word essay discussing whether continuous online learning programs should be mandatory for full-time employees.');

-- =================================================================================
-- 14. GAN CAU HOI VAO DE 02 (44 cau Listening & Reading) VA DE 03 (10 cau Speaking & Writing)
-- =================================================================================
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 1 FROM exams e JOIN questions q ON q.content = '[Part 1 - P1.01] Look at the conference room illustration and choose the statement that best describes it.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 2 FROM exams e JOIN questions q ON q.content = '[Part 1 - P1.02] Look at the distribution center shelves and choose the best description.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 3 FROM exams e JOIN questions q ON q.content = '[Part 1 - P1.03] Look at the coffee shop counter illustration and select the correct statement.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 4 FROM exams e JOIN questions q ON q.content = '[Part 1 - P1.04] Look at the airport terminal board scene and pick the accurate description.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 5 FROM exams e JOIN questions q ON q.content = '[Part 2 - P2.01] Where will the annual budget review take place?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 6 FROM exams e JOIN questions q ON q.content = '[Part 2 - P2.02] Did Ms. Rivera confirm the delivery schedule with the supplier?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 7 FROM exams e JOIN questions q ON q.content = '[Part 2 - P2.03] Who is responsible for onboarding the new software engineers?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 8 FROM exams e JOIN questions q ON q.content = '[Part 2 - P2.04] Why was the morning flight to Osaka delayed?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 9 FROM exams e JOIN questions q ON q.content = '[Part 2 - P2.05] Would you prefer to meet online or in person tomorrow?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 10 FROM exams e JOIN questions q ON q.content = '[Part 2 - P2.06] Have the quarterly sales figures been verified yet?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 11 FROM exams e JOIN questions q ON q.content = '[Part 3 - P3.01] Why was the accounting software update postponed?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 12 FROM exams e JOIN questions q ON q.content = '[Part 3 - P3.02] When will the system rollout now take place?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 13 FROM exams e JOIN questions q ON q.content = '[Part 3 - P3.03] What will the woman do next?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 14 FROM exams e JOIN questions q ON q.content = '[Part 3 - P3.04] What problem does the hotel guest mention?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 15 FROM exams e JOIN questions q ON q.content = '[Part 3 - P3.05] How does the receptionist resolve the issue?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 16 FROM exams e JOIN questions q ON q.content = '[Part 3 - P3.06] Why does Mr. Park request a printed receipt?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 17 FROM exams e JOIN questions q ON q.content = '[Part 4 - P4.01] Where is this announcement most likely being made?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 18 FROM exams e JOIN questions q ON q.content = '[Part 4 - P4.02] How can visitors reach the third-floor food court until 2 P.M.?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 19 FROM exams e JOIN questions q ON q.content = '[Part 4 - P4.03] What is offered for free on the ground floor?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 20 FROM exams e JOIN questions q ON q.content = '[Part 4 - P4.04] Who is most likely listening to this voicemail message?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 21 FROM exams e JOIN questions q ON q.content = '[Part 4 - P4.05] How many total attendees are expected at Thursday''s workshop?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 22 FROM exams e JOIN questions q ON q.content = '[Part 4 - P4.06] What does Brian ask Hannah to confirm?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 23 FROM exams e JOIN questions q ON q.content = 'All expense reimbursement claims must be submitted _____ the fifteenth day of each month.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 24 FROM exams e JOIN questions q ON q.content = 'The marketing director spoke _____ about the upcoming regional product campaign.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 25 FROM exams e JOIN questions q ON q.content = '_____ the heavy rain, over three hundred guests attended the grand opening ceremony.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 26 FROM exams e JOIN questions q ON q.content = 'Applicants are advised to bring two copies of _____ resume to the interview.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 27 FROM exams e JOIN questions q ON q.content = 'Once the new assembly line becomes fully _____, daily output will rise by thirty percent.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 28 FROM exams e JOIN questions q ON q.content = 'Neither the branch manager nor the regional supervisors _____ notified about the policy revision.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 29 FROM exams e JOIN questions q ON q.content = 'Should you require any further _____, please contact our technical support hotline.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 30 FROM exams e JOIN questions q ON q.content = 'Greenway Logistics offers express shipping services that are significantly faster _____ traditional freight.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 31 FROM exams e JOIN questions q ON q.content = 'Employees who wish to enroll in the leadership seminar must register no _____ than May 10.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 32 FROM exams e JOIN questions q ON q.content = 'By the time the external auditors arrive tomorrow morning, our finance team _____ the balance sheets.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 33 FROM exams e JOIN questions q ON q.content = '[Part 6 - P6.01] Choose the best option for blank (1) in the internal office memo.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 34 FROM exams e JOIN questions q ON q.content = '[Part 6 - P6.02] Choose the best transition for blank (2) in the internal office memo.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 35 FROM exams e JOIN questions q ON q.content = '[Part 6 - P6.03] Choose the best sentence/phrase for blank (1) in the customer notice email.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 36 FROM exams e JOIN questions q ON q.content = '[Part 6 - P6.04] Choose the appropriate word for blank (2) in the customer notice email.' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 37 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.01] What is the main purpose of the notice from Veridian Tech?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 38 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.02] By when must employees sign up for a session?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 39 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.03] Who is eligible to create custom project templates in TaskFlow Pro?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 40 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.04] What does TaskFlow Pro replace starting August 1?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 41 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.05] Why did Oakridge Roasters issue the press release?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 42 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.06] How can customers qualify for a 15-percent beverage discount?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 43 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.07] How will Oakridge handle used coffee grounds across its Seattle branches?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 44 FROM exams e JOIN questions q ON q.content = '[Part 7 - P7.08] What perk is offered on October 15 between 8 A.M. and 11 A.M.?' WHERE e.title = 'TOEIC Listening & Reading Practice Set 02' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

-- Gan 10 nhiem vu Speaking & Writing vao De 03
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 1 FROM exams e JOIN questions q ON q.content = '[Speaking Q1-Q2 - Read a text aloud] Please read the following public transit announcement clearly and naturally.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 2 FROM exams e JOIN questions q ON q.content = '[Speaking Q3-Q4 - Describe a picture] Describe the workplace illustration shown below in as much detail as you can.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 3 FROM exams e JOIN questions q ON q.content = '[Speaking Q5-Q7 - Respond to questions] Describe one software tool you rely on for work or study and explain why it helps you stay organized.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 4 FROM exams e JOIN questions q ON q.content = '[Speaking Q8-Q10 - Respond using information provided] A colleague calls to ask about the morning keynote schedule. Respond using the conference schedule below.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 5 FROM exams e JOIN questions q ON q.content = '[Speaking Q11 - Express an opinion] Do you agree or disagree that companies should offer flexible remote work options at least two days a week? Support your opinion.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 6 FROM exams e JOIN questions q ON q.content = '[Writing Q1 - Picture Sentence] Write ONE grammatically correct sentence based on the meeting picture using BOTH keywords: "chart" and "meeting".' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 7 FROM exams e JOIN questions q ON q.content = '[Writing Q2 - Picture Sentence] Write ONE grammatically correct sentence based on the coffee shop picture using BOTH keywords: "behind" and "counter".' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 8 FROM exams e JOIN questions q ON q.content = '[Writing Q6 - Respond to Email] Read the HR training inquiry below and write a response asking TWO questions and giving ONE scheduling suggestion.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 9 FROM exams e JOIN questions q ON q.content = '[Writing Q7 - Respond to Customer Complaint] Read the client email about a delayed shipment and write a professional apology offering TWO solutions.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
INSERT INTO exams_questions (exam_id, question_id, order_index)
SELECT e.id, q.id, 10 FROM exams e JOIN questions q ON q.content = '[Writing Q8 - Opinion Essay] Write a structured 250-300 word essay discussing whether continuous online learning programs should be mandatory for full-time employees.' WHERE e.title = 'TOEIC Speaking & Writing Practice Set 03' AND NOT EXISTS (SELECT 1 FROM exams_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);
