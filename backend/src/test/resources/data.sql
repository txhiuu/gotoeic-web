-- 1. Users
INSERT INTO users (email, password, full_name, role, is_active) VALUES
('admin@gmail.com',   '123456', 'Quan Tri Vien',        'ADMIN',   TRUE),
('student@gmail.com', '123456', 'Nguyen Van Sinh Vien', 'STUDENT', TRUE),
('locked@gmail.com',  'abc123', 'Tai Khoan Bi Khoa',    'STUDENT', FALSE),
('other@gmail.com',   'matkhau_rieng', 'Hoc Vien Khac', 'STUDENT', TRUE);

-- 2. Parts, Topics, Levels
INSERT INTO parts (code, name, skill, description, default_question_count, sort_order) VALUES
('Part 1', 'Photographs', 'LISTENING', 'Mo ta hinh anh trong phan Nghe TOEIC', 6, 1),
('Part 2', 'Question-Response', 'LISTENING', 'Hoi - Dap ngan 3 lua chon A, B, C', 25, 2),
('Part 3', 'Conversations', 'LISTENING', 'Hoi thoai ngan giua hai hoac ba nguoi', 39, 3),
('Part 4', 'Short Talks', 'LISTENING', 'Bai noi / thong bao ngan doc thoai', 30, 4),
('Part 5', 'Incomplete Sentences', 'READING', 'Dien vao cho trong ngu phap va tu vung', 30, 5),
('Part 6', 'Text Completion', 'READING', 'Hoan thanh doan van / thu tin van phong', 16, 6),
('Part 7', 'Reading Comprehension', 'READING', 'Doc hieu doan don va doan kep', 54, 7),
('Speaking', 'TOEIC Speaking', 'SPEAKING', 'Luyen noi theo cac dang bai chuan ETS', 11, 8),
('Writing', 'TOEIC Writing', 'WRITING', 'Luyen viet cau, phan hoi email va bai luan', 8, 9);

INSERT INTO topics (name, description) VALUES
('Office & Business Operations', 'Quy trinh van phong va van hanh doanh nghiep'),
('Human Resources & Recruitment', 'Tuyen dung, dao tao va quan tri nhan su');

INSERT INTO levels (name, description, sort_order) VALUES
('Beginner (250-450)', 'Nen tang ngu phap va tu vung co ban', 1),
('Intermediate (455-650)', 'Muc trung cap, giao tiep cong so thong dung', 2);

-- 3. Exams
INSERT INTO exams (title, description, duration_minutes, is_public, created_by) VALUES
('De thi thu TOEIC Full Test 01', 'De thi thu sat voi de thi that, gom 200 cau.', 120, TRUE, 1);

-- 4. Questions (giu dung 2 cau cho de 1 de tuong thich bo test hien tai)
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part, part_id, question_type, topic_id, level_id) VALUES
('The manager requested that all employees _____ the safety training.', 'attend', 'attends', 'attending', 'attended', 'A', 'request that + S + V(bare)', 'Part 5', 5, 'MCQ', 2, 2),
('The company will _____ a new product line next month.', 'launch', 'launching', 'launched', 'launches', 'A', 'Sau will dung V nguyen mau', 'Part 5', 5, 'MCQ', 1, 2);

-- 5. Gan cau hoi vao de thi
INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES
(1, 1, 1),
(1, 2, 2);

-- 6. Lich su thi mau + chi tiet cau tra loi
INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions, exam_type, status) VALUES
(2, 1, 5.0, 1, 2, 'MOCK', 'SUBMITTED');

INSERT INTO user_exam_details (selected_option, is_correct, questions_id, user_exam_id, is_flagged) VALUES
('A', 1, 1, 1, FALSE),
('C', 0, 2, 1, TRUE);
