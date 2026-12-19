-- WP-3 Post-Migration READ-ONLY Verification Script
-- Uses pure 7-bit ASCII SQL with PostgreSQL Unicode escape literal U&'...'
-- so execution via psql -f is independent of Windows console codepage.
-- Strictly READ-ONLY: zero INSERT, UPDATE, DELETE, or DDL statements.

SELECT '=== 1. VERIFY FULL TEST 01 (ACCENTED KEPT, UNACCENTED REMOVED) ===' AS section;
SELECT e.id,
       e.title,
       e.duration_minutes,
       e.is_public,
       (SELECT COUNT(*) FROM exams_questions eq WHERE eq.exam_id = e.id) AS linked_questions,
       (SELECT COUNT(*) FROM exam_results er WHERE er.exam_id = e.id) AS result_count
FROM exams e
WHERE e.title IN (
    U&'\0110\1EC1 thi th\1EED TOEIC Full Test 01',
    'De thi thu TOEIC Full Test 01'
)
ORDER BY e.id;

SELECT '=== 2. VERIFY QUESTION ID 3 (MS. JOHNSON) CLASSIFICATION ===' AS section;
SELECT q.id,
       q.part,
       p.code AS part_code,
       t.name AS topic_name,
       l.name AS level_name,
       q.question_type,
       q.content
FROM questions q
LEFT JOIN parts p ON p.id = q.part_id
LEFT JOIN topics t ON t.id = q.topic_id
LEFT JOIN levels l ON l.id = q.level_id
WHERE q.content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
ORDER BY q.id;

SELECT '=== 3. VERIFY 3 ORIGINAL QUESTIONS RETAINED ===' AS section;
SELECT q.id,
       q.part_id,
       q.topic_id,
       q.level_id,
       q.content
FROM questions q
WHERE q.content IN (
    'The manager requested that all employees _____ the safety training.',
    'The company will _____ a new product line next month.',
    'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
)
ORDER BY q.id;

SELECT '=== 4. DISTRIBUTION BY PART AND SKILL ===' AS section;
SELECT p.sort_order,
       p.code,
       p.skill,
       COUNT(q.id) AS question_count
FROM parts p
LEFT JOIN questions q ON q.part_id = p.id
GROUP BY p.id, p.sort_order, p.code, p.skill
ORDER BY p.sort_order;

SELECT '=== 5. ALL EXAMS & LINKED QUESTION COUNTS ===' AS section;
SELECT e.id,
       e.title,
       COUNT(eq.question_id) AS linked_questions,
       (SELECT COUNT(*) FROM exam_results er WHERE er.exam_id = e.id) AS exam_results_count
FROM exams e
LEFT JOIN exams_questions eq ON eq.exam_id = e.id
GROUP BY e.id, e.title
ORDER BY e.id;

SELECT '=== 5B. LIST 10 SPEAKING & WRITING QUESTIONS (READ-ONLY VERIFICATION) ===' AS section;
SELECT q.id,
       q.part,
       q.question_type,
       q.content,
       e.title AS linked_exam
FROM questions q
JOIN parts p ON p.id = q.part_id
LEFT JOIN exams_questions eq ON eq.question_id = q.id
LEFT JOIN exams e ON e.id = eq.exam_id
WHERE p.skill IN ('SPEAKING', 'WRITING')
ORDER BY q.id;

SELECT '=== 5C. LIST 10 NEW DATASET PART 5 QUESTIONS (NO [Part % PREFIX) ===' AS section;
SELECT q.id,
       q.part,
       q.question_type,
       q.content,
       e.title AS linked_exam
FROM questions q
JOIN exams_questions eq ON eq.question_id = q.id
JOIN exams e ON e.id = eq.exam_id
WHERE q.part = 'Part 5'
  AND e.title = 'TOEIC Listening & Reading Practice Set 02'
ORDER BY q.id;

SELECT '=== 6. STRUCTURED WP-3 INTEGRITY & FK ASSERTIONS ===' AS section;
WITH stats AS (
    SELECT
        (SELECT COUNT(*) FROM exams WHERE title = U&'\0110\1EC1 thi th\1EED TOEIC Full Test 01') AS accented_full_test_01_count,
        (SELECT COUNT(*) FROM exams WHERE title = 'De thi thu TOEIC Full Test 01') AS unaccented_full_test_01_count,
        (SELECT COUNT(*) FROM questions q
         JOIN parts p ON p.id = q.part_id
         JOIN topics t ON t.id = q.topic_id
         JOIN levels l ON l.id = q.level_id
         WHERE q.id = 3
           AND q.content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.') AS q3_valid_classification,
        (SELECT COUNT(*) FROM exams) AS exams_count,
        (SELECT COUNT(*) FROM questions) AS questions_count,
        (SELECT COUNT(*) FROM exams_questions) AS exams_questions_count,
        (SELECT COUNT(*) FROM parts) AS parts_count,
        (SELECT COUNT(*) FROM topics) AS topics_count,
        (SELECT COUNT(*) FROM levels) AS levels_count,
        (SELECT COUNT(*) FROM questions
         WHERE content IN (
             'The manager requested that all employees _____ the safety training.',
             'The company will _____ a new product line next month.',
             'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
         )) AS original_questions_count,
        (SELECT COUNT(DISTINCT q.id)
         FROM questions q
         JOIN parts p ON p.id = q.part_id
         JOIN exams_questions eq ON eq.question_id = q.id
         JOIN exams e ON e.id = eq.exam_id
         WHERE p.skill IN ('LISTENING', 'READING', 'SPEAKING', 'WRITING')
           AND e.title IN (
               'TOEIC Listening & Reading Practice Set 02',
               'TOEIC Speaking & Writing Practice Set 03'
           )
           AND q.content NOT IN (
               'The manager requested that all employees _____ the safety training.',
               'The company will _____ a new product line next month.',
               'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
           )) AS dataset_questions_count,
        (SELECT COUNT(DISTINCT q.id)
         FROM questions q
         JOIN parts p ON p.id = q.part_id
         JOIN exams_questions eq ON eq.question_id = q.id
         JOIN exams e ON e.id = eq.exam_id
         WHERE p.skill IN ('LISTENING', 'READING')
           AND e.title = 'TOEIC Listening & Reading Practice Set 02'
           AND q.content NOT IN (
               'The manager requested that all employees _____ the safety training.',
               'The company will _____ a new product line next month.',
               'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
           )) AS dataset_lr_questions_count,
        (SELECT COUNT(DISTINCT q.id)
         FROM questions q
         JOIN parts p ON p.id = q.part_id
         JOIN exams_questions eq ON eq.question_id = q.id
         JOIN exams e ON e.id = eq.exam_id
         WHERE p.skill IN ('SPEAKING', 'WRITING')
           AND e.title = 'TOEIC Speaking & Writing Practice Set 03'
           AND q.content NOT IN (
               'The manager requested that all employees _____ the safety training.',
               'The company will _____ a new product line next month.',
               'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
           )) AS dataset_sw_questions_count,
        (SELECT COUNT(DISTINCT eq.question_id)
         FROM exams_questions eq
         JOIN exams e ON e.id = eq.exam_id
         WHERE e.title IN (
             'TOEIC Listening & Reading Practice Set 02',
             'TOEIC Speaking & Writing Practice Set 03'
         )) AS dataset_distinct_in_sets_count,
        (SELECT COUNT(*) FROM (
            SELECT eq.question_id
            FROM exams_questions eq
            JOIN exams e ON e.id = eq.exam_id
            WHERE e.title IN (
                'TOEIC Listening & Reading Practice Set 02',
                'TOEIC Speaking & Writing Practice Set 03'
            )
            GROUP BY eq.question_id
            HAVING COUNT(DISTINCT eq.exam_id) > 1
        ) ov) AS dataset_overlap_between_sets,
        (SELECT COUNT(*)
         FROM exams_questions eq
         JOIN exams e ON e.id = eq.exam_id
         JOIN questions q ON q.id = eq.question_id
         WHERE e.title IN (
             'TOEIC Listening & Reading Practice Set 02',
             'TOEIC Speaking & Writing Practice Set 03'
         )
           AND (q.id IN (1, 2, 3) OR q.content IN (
               'The manager requested that all employees _____ the safety training.',
               'The company will _____ a new product line next month.',
               'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
           ))) AS originals_in_dataset_sets,
        (SELECT COUNT(*)
         FROM questions q
         WHERE q.content NOT IN (
             'The manager requested that all employees _____ the safety training.',
             'The company will _____ a new product line next month.',
             'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
         )
           AND NOT EXISTS (
               SELECT 1
               FROM exams_questions eq
               JOIN exams e ON e.id = eq.exam_id
               WHERE eq.question_id = q.id
                 AND e.title IN (
                     'TOEIC Listening & Reading Practice Set 02',
                     'TOEIC Speaking & Writing Practice Set 03'
                 )
           )) AS unlinked_dataset_questions,
        (SELECT COUNT(*) FROM questions q JOIN parts p ON p.id = q.part_id WHERE p.code = 'Part 5') AS part5_count,
        (SELECT COUNT(DISTINCT p.skill) FROM questions q JOIN parts p ON p.id = q.part_id) AS skills_covered_count,
        (SELECT COUNT(*) FROM questions WHERE part_id IS NULL) AS missing_part_id,
        (SELECT COUNT(*) FROM questions WHERE topic_id IS NULL) AS missing_topic_id,
        (SELECT COUNT(*) FROM questions WHERE level_id IS NULL) AS missing_level_id,
        (SELECT COUNT(*) FROM questions q
         WHERE (q.content IN (
                    'The manager requested that all employees _____ the safety training.',
                    'The company will _____ a new product line next month.',
                    'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
                )
                OR EXISTS (
                    SELECT 1
                    FROM exams_questions eq
                    JOIN exams e ON e.id = eq.exam_id
                    WHERE eq.question_id = q.id
                      AND e.title IN (
                          'TOEIC Listening & Reading Practice Set 02',
                          'TOEIC Speaking & Writing Practice Set 03'
                      )
                ))
           AND (q.part_id IS NULL OR q.topic_id IS NULL OR q.level_id IS NULL)) AS missing_dataset_classification,
        (SELECT COUNT(*) FROM questions q LEFT JOIN parts p ON p.id = q.part_id WHERE q.part_id IS NOT NULL AND p.id IS NULL) AS orphan_part_fk,
        (SELECT COUNT(*) FROM questions q LEFT JOIN topics t ON t.id = q.topic_id WHERE q.topic_id IS NOT NULL AND t.id IS NULL) AS orphan_topic_fk,
        (SELECT COUNT(*) FROM questions q LEFT JOIN levels l ON l.id = q.level_id WHERE q.level_id IS NOT NULL AND l.id IS NULL) AS orphan_level_fk,
        (SELECT COUNT(*) FROM exams_questions eq
         LEFT JOIN exams e ON e.id = eq.exam_id
         LEFT JOIN questions q ON q.id = eq.question_id
         WHERE e.id IS NULL OR q.id IS NULL) AS orphan_exam_links,
        (SELECT COUNT(*) FROM exam_results er
         LEFT JOIN users u ON u.id = er.user_id
         LEFT JOIN exams e ON e.id = er.exam_id
         WHERE u.id IS NULL OR e.id IS NULL) AS orphan_exam_results,
        (SELECT COUNT(*) FROM user_exam_details d
         LEFT JOIN exam_results er ON er.id = d.user_exam_id
         LEFT JOIN questions q ON q.id = d.questions_id
         WHERE er.id IS NULL OR q.id IS NULL) AS orphan_user_exam_details,
        (SELECT COUNT(*) FROM exams e
         LEFT JOIN users u ON u.id = e.created_by
         WHERE e.created_by IS NOT NULL AND u.id IS NULL) AS orphan_exam_created_by,
        (SELECT COUNT(*) FROM exam_results er
         LEFT JOIN topics t ON t.id = er.topic_id
         WHERE er.topic_id IS NOT NULL AND t.id IS NULL) AS orphan_result_topic_fk,
        (SELECT COUNT(*) FROM exam_results er
         LEFT JOIN levels l ON l.id = er.level_id
         WHERE er.level_id IS NOT NULL AND l.id IS NULL) AS orphan_result_level_fk,
        (SELECT COUNT(*) FROM (
            SELECT exam_id, question_id FROM exams_questions GROUP BY exam_id, question_id HAVING COUNT(*) > 1
        ) dup_eq) AS duplicate_eq_links,
        (SELECT COUNT(*) FROM (
            SELECT content FROM questions GROUP BY content HAVING COUNT(*) > 1
        ) dup_q) AS duplicate_question_contents,
        (SELECT COUNT(*) FROM (
            SELECT title FROM exams GROUP BY title HAVING COUNT(*) > 1
        ) dup_e) AS duplicate_exam_titles
),
checks AS (
    SELECT 1  AS ord, 'WP3_CHECK' AS tag, 'accented_full_test_01_count'    AS check_name, accented_full_test_01_count    AS actual_val, '= 1'  AS expected_rule, (accented_full_test_01_count = 1)    AS ok FROM stats
    UNION ALL
    SELECT 2,  'WP3_CHECK', 'unaccented_full_test_01_count',  unaccented_full_test_01_count,  '= 0',  (unaccented_full_test_01_count = 0) FROM stats
    UNION ALL
    SELECT 3,  'WP3_CHECK', 'q3_valid_classification',        q3_valid_classification,        '= 1',  (q3_valid_classification = 1) FROM stats
    UNION ALL
    SELECT 4,  'WP3_CHECK', 'exams_count',                    exams_count,                    '= 3',  (exams_count = 3) FROM stats
    UNION ALL
    SELECT 5,  'WP3_CHECK', 'questions_count',                questions_count,                '= 57', (questions_count = 57) FROM stats
    UNION ALL
    SELECT 6,  'WP3_CHECK', 'exams_questions_count',          exams_questions_count,          '= 57', (exams_questions_count = 57) FROM stats
    UNION ALL
    SELECT 7,  'WP3_CHECK', 'parts_count',                    parts_count,                    '= 9',  (parts_count = 9) FROM stats
    UNION ALL
    SELECT 8,  'WP3_CHECK', 'topics_count',                   topics_count,                   '= 8',  (topics_count = 8) FROM stats
    UNION ALL
    SELECT 9,  'WP3_CHECK', 'levels_count',                   levels_count,                   '= 4',  (levels_count = 4) FROM stats
    UNION ALL
    SELECT 10, 'WP3_CHECK', 'original_questions_count',       original_questions_count,       '= 3',  (original_questions_count = 3) FROM stats
    UNION ALL
    SELECT 11, 'WP3_CHECK', 'dataset_questions_count',        dataset_questions_count,        '= 54', (dataset_questions_count = 54) FROM stats
    UNION ALL
    SELECT 12, 'WP3_CHECK', 'part5_count',                    part5_count,                    '= 13', (part5_count = 13) FROM stats
    UNION ALL
    SELECT 13, 'WP3_CHECK', 'skills_covered_count',           skills_covered_count,           '= 4',  (skills_covered_count = 4) FROM stats
    UNION ALL
    SELECT 14, 'WP3_CHECK', 'missing_part_id',                missing_part_id,                '= 0',  (missing_part_id = 0) FROM stats
    UNION ALL
    SELECT 15, 'WP3_CHECK', 'missing_dataset_classification', missing_dataset_classification, '= 0',  (missing_dataset_classification = 0) FROM stats
    UNION ALL
    SELECT 16, 'WP3_CHECK', 'orphan_part_fk',                 orphan_part_fk,                 '= 0',  (orphan_part_fk = 0) FROM stats
    UNION ALL
    SELECT 17, 'WP3_CHECK', 'orphan_topic_fk',                orphan_topic_fk,                '= 0',  (orphan_topic_fk = 0) FROM stats
    UNION ALL
    SELECT 18, 'WP3_CHECK', 'orphan_level_fk',                orphan_level_fk,                '= 0',  (orphan_level_fk = 0) FROM stats
    UNION ALL
    SELECT 19, 'WP3_CHECK', 'orphan_exam_links',              orphan_exam_links,              '= 0',  (orphan_exam_links = 0) FROM stats
    UNION ALL
    SELECT 20, 'WP3_CHECK', 'orphan_exam_results',            orphan_exam_results,            '= 0',  (orphan_exam_results = 0) FROM stats
    UNION ALL
    SELECT 21, 'WP3_CHECK', 'orphan_user_exam_details',       orphan_user_exam_details,       '= 0',  (orphan_user_exam_details = 0) FROM stats
    UNION ALL
    SELECT 22, 'WP3_CHECK', 'orphan_exam_created_by',         orphan_exam_created_by,         '= 0',  (orphan_exam_created_by = 0) FROM stats
    UNION ALL
    SELECT 23, 'WP3_CHECK', 'orphan_result_topic_fk',         orphan_result_topic_fk,         '= 0',  (orphan_result_topic_fk = 0) FROM stats
    UNION ALL
    SELECT 24, 'WP3_CHECK', 'orphan_result_level_fk',         orphan_result_level_fk,         '= 0',  (orphan_result_level_fk = 0) FROM stats
    UNION ALL
    SELECT 25, 'WP3_CHECK', 'total_orphan_records',
           (orphan_part_fk + orphan_topic_fk + orphan_level_fk + orphan_exam_links
            + orphan_exam_results + orphan_user_exam_details + orphan_exam_created_by
            + orphan_result_topic_fk + orphan_result_level_fk),
           '= 0',
           ((orphan_part_fk + orphan_topic_fk + orphan_level_fk + orphan_exam_links
             + orphan_exam_results + orphan_user_exam_details + orphan_exam_created_by
             + orphan_result_topic_fk + orphan_result_level_fk) = 0)
    FROM stats
    UNION ALL
    SELECT 26, 'WP3_CHECK', 'duplicate_eq_links',             duplicate_eq_links,             '= 0',  (duplicate_eq_links = 0) FROM stats
    UNION ALL
    SELECT 27, 'WP3_CHECK', 'duplicate_question_contents',    duplicate_question_contents,    '= 0',  (duplicate_question_contents = 0) FROM stats
    UNION ALL
    SELECT 28, 'WP3_CHECK', 'duplicate_exam_titles',          duplicate_exam_titles,          '= 0',  (duplicate_exam_titles = 0) FROM stats
    UNION ALL
    SELECT 29, 'WP3_CHECK', 'dataset_lr_questions_count',     dataset_lr_questions_count,     '= 44', (dataset_lr_questions_count = 44) FROM stats
    UNION ALL
    SELECT 30, 'WP3_CHECK', 'dataset_sw_questions_count',     dataset_sw_questions_count,     '= 10', (dataset_sw_questions_count = 10) FROM stats
    UNION ALL
    SELECT 31, 'WP3_CHECK', 'dataset_distinct_in_sets_count', dataset_distinct_in_sets_count, '= 54', (dataset_distinct_in_sets_count = 54) FROM stats
    UNION ALL
    SELECT 32, 'WP3_CHECK', 'dataset_overlap_between_sets',   dataset_overlap_between_sets,   '= 0',  (dataset_overlap_between_sets = 0) FROM stats
    UNION ALL
    SELECT 33, 'WP3_CHECK', 'originals_in_dataset_sets',      originals_in_dataset_sets,      '= 0',  (originals_in_dataset_sets = 0) FROM stats
    UNION ALL
    SELECT 34, 'WP3_CHECK', 'unlinked_dataset_questions',     unlinked_dataset_questions,     '= 0',  (unlinked_dataset_questions = 0) FROM stats
    UNION ALL
    SELECT 35, 'WP3_INFO',  'missing_topic_id',               missing_topic_id,               'optional NULL', TRUE FROM stats
    UNION ALL
    SELECT 36, 'WP3_INFO',  'missing_level_id',               missing_level_id,               'optional NULL', TRUE FROM stats
)
SELECT tag,
       check_name,
       actual_val,
       expected_rule,
       CASE WHEN ok THEN 'PASS' ELSE 'FAIL' END AS status
FROM checks
ORDER BY ord;
