-- WP-3 Read-only pre-check before backup, cleanup, and repeated migration

SELECT '=== 1. EXAMS MATCHING FULL TEST 01 ===' AS section;
SELECT e.id,
       e.title,
       e.duration_minutes,
       e.is_public,
       (SELECT COUNT(*) FROM exams_questions eq WHERE eq.exam_id = e.id) AS linked_questions,
       (SELECT COUNT(*) FROM exam_results er WHERE er.exam_id = e.id) AS result_count
FROM exams e
WHERE e.title IN ('Đề thi thử TOEIC Full Test 01', 'De thi thu TOEIC Full Test 01')
ORDER BY e.id;

SELECT '=== 2. QUESTION MS. JOHNSON CURRENT STATE ===' AS section;
SELECT q.id,
       q.part,
       q.part_id,
       q.topic_id,
       q.level_id,
       q.question_type,
       q.content
FROM questions q
WHERE q.content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.'
ORDER BY q.id;

SELECT '=== 3. TARGET TAXONOMY VERIFICATION ===' AS section;
SELECT 'part' AS entity, id, code AS name FROM parts WHERE code = 'Part 5'
UNION ALL
SELECT 'topic' AS entity, id, name FROM topics WHERE name = 'Finance & Accounting'
UNION ALL
SELECT 'level' AS entity, id, name FROM levels WHERE name = 'Intermediate (455-650)';

SELECT '=== 4. FOREIGN KEYS REFERENCING EXAMS ===' AS section;
SELECT c.relname AS child_table,
       a.attname AS fk_column,
       con.conname AS constraint_name
FROM pg_constraint con
JOIN pg_class c ON c.oid = con.conrelid
JOIN pg_attribute a ON a.attrelid = con.conrelid AND a.attnum = ANY(con.conkey)
WHERE con.confrelid = 'exams'::regclass
  AND con.contype = 'f'
ORDER BY c.relname, a.attname;

SELECT '=== 5. CLASSIFICATION & ORPHAN FK PRE-CHECK ===' AS section;
SELECT
    (SELECT COUNT(*) FROM questions WHERE part_id IS NULL) AS missing_part_id,
    (SELECT COUNT(*) FROM questions WHERE topic_id IS NULL) AS missing_topic_id,
    (SELECT COUNT(*) FROM questions WHERE level_id IS NULL) AS missing_level_id,
    (SELECT COUNT(*) FROM exams_questions eq
     LEFT JOIN exams e ON e.id = eq.exam_id
     LEFT JOIN questions q ON q.id = eq.question_id
     WHERE e.id IS NULL OR q.id IS NULL) AS orphan_exam_links,
    (SELECT COUNT(*) FROM exam_results er
     LEFT JOIN users u ON u.id = er.user_id
     LEFT JOIN exams e ON e.id = er.exam_id
     WHERE u.id IS NULL OR e.id IS NULL) AS orphan_exam_results;
