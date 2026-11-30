-- 1. Users
INSERT INTO users (email, password, full_name, role, is_active) VALUES
('admin@gmail.com',   '123456', 'Quan Tri Vien',        'ADMIN',   TRUE),
('student@gmail.com', '123456', 'Nguyen Van Sinh Vien', 'STUDENT', TRUE),
('locked@gmail.com',  'abc123', 'Tai Khoan Bi Khoa',    'STUDENT', FALSE),
('other@gmail.com',   'matkhau_rieng', 'Hoc Vien Khac', 'STUDENT', TRUE);

-- 2. Exams
INSERT INTO exams (title, description, duration_minutes) VALUES
('De thi thu TOEIC Full Test 01', 'De thi thu sat voi de thi that, gom 200 cau.', 120);

-- 3. Questions (Không có exam_id)
INSERT INTO questions (content, option_a, option_b, option_c, option_d, correct_answer, explanation, part) VALUES
('The manager requested that all employees _____ the safety training.', 'attend', 'attends', 'attending', 'attended', 'A', 'request that + S + V(bare)', 'Part 5'),
('The company will _____ a new product line next month.', 'launch', 'launching', 'launched', 'launches', 'A', 'Sau will dung V nguyen mau', 'Part 5');

-- 4. Gán câu hỏi vào đề thi (Bảng trung gian)
INSERT INTO exams_questions (exam_id, question_id, order_index) VALUES
(1, 1, 1),
(1, 2, 2);

-- 5. Lịch sử thi
INSERT INTO exam_results (user_id, exam_id, score, total_correct, total_questions) VALUES
(2, 1, 5.0, 1, 2);
