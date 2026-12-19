-- READ-ONLY VERIFICATION FOR GOTOEIC - MOCK TEST 01 (PostgreSQL 18)
-- Safe SELECT-only checks (26 assertions): verifies counts, uniqueness, all FKs,
-- stimulus/image/audio completeness, nullable Speaking/Writing answers, historical FKs, and UTF-8 integrity.

WITH target_exam AS (
    SELECT id FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01'
),
checks AS (
    SELECT 1 AS ord, 'mock01_exam_exists' AS chk,
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01')::text AS actual,
           '1' AS expected,
           ((SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01') = 1) AS passed
    UNION ALL
    SELECT 2, 'mock01_exam_title_utf8',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01' AND title = U&'GoToeic \2013 Mock Test 01')::text,
           '1',
           ((SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01' AND title = U&'GoToeic \2013 Mock Test 01') = 1)
    UNION ALL
    SELECT 3, 'mock01_exam_sections_count',
           (SELECT COUNT(*) FROM exam_sections WHERE exam_id = (SELECT id FROM target_exam))::text,
           '4',
           ((SELECT COUNT(*) FROM exam_sections WHERE exam_id = (SELECT id FROM target_exam)) = 4)
    UNION ALL
    SELECT 4, 'mock01_total_linked_questions',
           (SELECT COUNT(*) FROM exams_questions WHERE exam_id = (SELECT id FROM target_exam))::text,
           '219',
           ((SELECT COUNT(*) FROM exams_questions WHERE exam_id = (SELECT id FROM target_exam)) = 219)
    UNION ALL
    SELECT 5, 'mock01_questions_by_code_count',
           (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%')::text,
           '219',
           ((SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%') = 219)
    UNION ALL
    SELECT 6, 'mock01_part1_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 1')::text,
           '6',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 1') = 6)
    UNION ALL
    SELECT 7, 'mock01_part2_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 2')::text,
           '25',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 2') = 25)
    UNION ALL
    SELECT 8, 'mock01_part3_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 3')::text,
           '39',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 3') = 39)
    UNION ALL
    SELECT 9, 'mock01_part4_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 4')::text,
           '30',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 4') = 30)
    UNION ALL
    SELECT 10, 'mock01_part5_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 5')::text,
           '30',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 5') = 30)
    UNION ALL
    SELECT 11, 'mock01_part6_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 6')::text,
           '16',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 6') = 16)
    UNION ALL
    SELECT 12, 'mock01_part7_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 7')::text,
           '54',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Part 7') = 54)
    UNION ALL
    SELECT 13, 'mock01_speaking_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Speaking')::text,
           '11',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Speaking') = 11)
    UNION ALL
    SELECT 14, 'mock01_writing_count',
           (SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Writing')::text,
           '8',
           ((SELECT COUNT(*) FROM exams_questions eq JOIN questions q ON eq.question_id = q.id WHERE eq.exam_id = (SELECT id FROM target_exam) AND q.part = 'Writing') = 8)
    UNION ALL
    SELECT 15, 'mock01_stimuli_count',
           (SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT01_%')::text,
           '42',
           ((SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT01_%') = 42)
    UNION ALL
    SELECT 16, 'mock01_media_assets_count',
           (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT01_%')::text,
           '73',
           ((SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT01_%') = 73)
    UNION ALL
    SELECT 17, 'mock01_duplicate_question_codes',
           (SELECT COUNT(*) FROM (SELECT question_code FROM questions WHERE question_code LIKE 'MT01_%' GROUP BY question_code HAVING COUNT(*) > 1) d)::text,
           '0',
           ((SELECT COUNT(*) FROM (SELECT question_code FROM questions WHERE question_code LIKE 'MT01_%' GROUP BY question_code HAVING COUNT(*) > 1) d) = 0)
    UNION ALL
    SELECT 18, 'mock01_duplicate_stimulus_codes',
           (SELECT COUNT(*) FROM (SELECT stimulus_code FROM stimuli WHERE stimulus_code LIKE 'MT01_%' GROUP BY stimulus_code HAVING COUNT(*) > 1) d)::text,
           '0',
           ((SELECT COUNT(*) FROM (SELECT stimulus_code FROM stimuli WHERE stimulus_code LIKE 'MT01_%' GROUP BY stimulus_code HAVING COUNT(*) > 1) d) = 0)
    UNION ALL
    SELECT 19, 'mock01_duplicate_asset_codes',
           (SELECT COUNT(*) FROM (SELECT asset_code FROM media_assets WHERE asset_code LIKE 'MT01_%' GROUP BY asset_code HAVING COUNT(*) > 1) d)::text,
           '0',
           ((SELECT COUNT(*) FROM (SELECT asset_code FROM media_assets WHERE asset_code LIKE 'MT01_%' GROUP BY asset_code HAVING COUNT(*) > 1) d) = 0)
    UNION ALL
    SELECT 20, 'mock01_orphan_foreign_keys_all',
           (
               (SELECT COUNT(*) FROM questions q LEFT JOIN stimuli s ON q.stimulus_id = s.id WHERE q.stimulus_id IS NOT NULL AND s.id IS NULL) +
               (SELECT COUNT(*) FROM questions q LEFT JOIN parts p ON q.part_id = p.id WHERE q.part_id IS NOT NULL AND p.id IS NULL) +
               (SELECT COUNT(*) FROM questions q LEFT JOIN topics t ON q.topic_id = t.id WHERE q.topic_id IS NOT NULL AND t.id IS NULL) +
               (SELECT COUNT(*) FROM questions q LEFT JOIN levels l ON q.level_id = l.id WHERE q.level_id IS NOT NULL AND l.id IS NULL) +
               (SELECT COUNT(*) FROM stimuli s LEFT JOIN parts p ON s.part_id = p.id WHERE s.part_id IS NOT NULL AND p.id IS NULL) +
               (SELECT COUNT(*) FROM stimuli s LEFT JOIN media_assets m ON s.media_asset_id = m.id WHERE s.media_asset_id IS NOT NULL AND m.id IS NULL) +
               (SELECT COUNT(*) FROM exam_sections es LEFT JOIN exams e ON es.exam_id = e.id WHERE e.id IS NULL) +
               (SELECT COUNT(*) FROM exams_questions eq LEFT JOIN exams e ON eq.exam_id = e.id WHERE e.id IS NULL) +
               (SELECT COUNT(*) FROM exams_questions eq LEFT JOIN questions q ON eq.question_id = q.id WHERE q.id IS NULL) +
               (SELECT COUNT(*) FROM exam_results er LEFT JOIN users u ON er.user_id = u.id WHERE u.id IS NULL) +
               (SELECT COUNT(*) FROM exam_results er LEFT JOIN exams e ON er.exam_id = e.id WHERE e.id IS NULL) +
               (SELECT COUNT(*) FROM user_exam_details ued LEFT JOIN exam_results er ON ued.user_exam_id = er.id WHERE er.id IS NULL) +
               (SELECT COUNT(*) FROM user_exam_details ued LEFT JOIN questions q ON ued.questions_id = q.id WHERE q.id IS NULL)
           )::text,
           '0',
           ((
               (SELECT COUNT(*) FROM questions q LEFT JOIN stimuli s ON q.stimulus_id = s.id WHERE q.stimulus_id IS NOT NULL AND s.id IS NULL) +
               (SELECT COUNT(*) FROM questions q LEFT JOIN parts p ON q.part_id = p.id WHERE q.part_id IS NOT NULL AND p.id IS NULL) +
               (SELECT COUNT(*) FROM questions q LEFT JOIN topics t ON q.topic_id = t.id WHERE q.topic_id IS NOT NULL AND t.id IS NULL) +
               (SELECT COUNT(*) FROM questions q LEFT JOIN levels l ON q.level_id = l.id WHERE q.level_id IS NOT NULL AND l.id IS NULL) +
               (SELECT COUNT(*) FROM stimuli s LEFT JOIN parts p ON s.part_id = p.id WHERE s.part_id IS NOT NULL AND p.id IS NULL) +
               (SELECT COUNT(*) FROM stimuli s LEFT JOIN media_assets m ON s.media_asset_id = m.id WHERE s.media_asset_id IS NOT NULL AND m.id IS NULL) +
               (SELECT COUNT(*) FROM exam_sections es LEFT JOIN exams e ON es.exam_id = e.id WHERE e.id IS NULL) +
               (SELECT COUNT(*) FROM exams_questions eq LEFT JOIN exams e ON eq.exam_id = e.id WHERE e.id IS NULL) +
               (SELECT COUNT(*) FROM exams_questions eq LEFT JOIN questions q ON eq.question_id = q.id WHERE q.id IS NULL) +
               (SELECT COUNT(*) FROM exam_results er LEFT JOIN users u ON er.user_id = u.id WHERE u.id IS NULL) +
               (SELECT COUNT(*) FROM exam_results er LEFT JOIN exams e ON er.exam_id = e.id WHERE e.id IS NULL) +
               (SELECT COUNT(*) FROM user_exam_details ued LEFT JOIN exam_results er ON ued.user_exam_id = er.id WHERE er.id IS NULL) +
               (SELECT COUNT(*) FROM user_exam_details ued LEFT JOIN questions q ON ued.questions_id = q.id WHERE q.id IS NULL)
           ) = 0)
    UNION ALL
    SELECT 21, 'mock01_required_stimuli_links',
           (SELECT COUNT(*) FROM questions q JOIN stimuli s ON q.stimulus_id = s.id WHERE q.question_code LIKE 'MT01_%' AND (q.part IN ('Part 3', 'Part 4', 'Part 6', 'Part 7') OR (q.part = 'Speaking' AND q.task_number BETWEEN 8 AND 10)))::text,
           '142',
           ((SELECT COUNT(*) FROM questions q JOIN stimuli s ON q.stimulus_id = s.id WHERE q.question_code LIKE 'MT01_%' AND (q.part IN ('Part 3', 'Part 4', 'Part 6', 'Part 7') OR (q.part = 'Speaking' AND q.task_number BETWEEN 8 AND 10))) = 142
            AND (SELECT COUNT(*) FROM questions q WHERE q.question_code LIKE 'MT01_%' AND (q.part IN ('Part 3', 'Part 4', 'Part 6', 'Part 7') OR (q.part = 'Speaking' AND q.task_number BETWEEN 8 AND 10)) AND q.stimulus_id IS NULL) = 0)
    UNION ALL
    SELECT 22, 'mock01_required_images_count',
           (SELECT COUNT(*) FROM questions q WHERE q.question_code LIKE 'MT01_%' AND (q.part = 'Part 1' OR (q.part = 'Speaking' AND q.task_number IN (3, 4)) OR (q.part = 'Writing' AND q.task_number BETWEEN 1 AND 5)) AND NULLIF(TRIM(q.image_url), '') IS NOT NULL)::text,
           '13',
           ((SELECT COUNT(*) FROM questions q WHERE q.question_code LIKE 'MT01_%' AND (q.part = 'Part 1' OR (q.part = 'Speaking' AND q.task_number IN (3, 4)) OR (q.part = 'Writing' AND q.task_number BETWEEN 1 AND 5)) AND NULLIF(TRIM(q.image_url), '') IS NOT NULL) = 13)
    UNION ALL
    SELECT 23, 'mock01_required_audio_count',
           (SELECT COUNT(*) FROM questions q LEFT JOIN stimuli s ON q.stimulus_id = s.id WHERE q.question_code LIKE 'MT01_%' AND (q.part IN ('Part 1', 'Part 2', 'Part 3', 'Part 4') OR (q.part = 'Speaking' AND q.task_number BETWEEN 5 AND 10)) AND COALESCE(NULLIF(TRIM(q.audio_url), ''), NULLIF(TRIM(s.audio_url), '')) IS NOT NULL)::text,
           '106',
           ((SELECT COUNT(*) FROM questions q LEFT JOIN stimuli s ON q.stimulus_id = s.id WHERE q.question_code LIKE 'MT01_%' AND (q.part IN ('Part 1', 'Part 2', 'Part 3', 'Part 4') OR (q.part = 'Speaking' AND q.task_number BETWEEN 5 AND 10)) AND COALESCE(NULLIF(TRIM(q.audio_url), ''), NULLIF(TRIM(s.audio_url), '')) IS NOT NULL) = 106)
    UNION ALL
    SELECT 24, 'mock01_answer_nullability_valid',
           (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%' AND ((question_type = 'MCQ' AND (correct_answer IS NULL OR correct_answer NOT IN ('A', 'B', 'C', 'D'))) OR (question_type IN ('SPEAKING', 'WRITING') AND correct_answer IS NOT NULL)))::text,
           '0',
           ((SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%' AND ((question_type = 'MCQ' AND (correct_answer IS NULL OR correct_answer NOT IN ('A', 'B', 'C', 'D'))) OR (question_type IN ('SPEAKING', 'WRITING') AND correct_answer IS NOT NULL))) = 0)
    UNION ALL
    SELECT 25, 'mock01_classification_assigned',
           (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%' AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL))::text,
           '0',
           ((SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%' AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL)) = 0)
    UNION ALL
    SELECT 26, 'mock01_vietnamese_utf8_intact',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01' AND description LIKE U&'B\1ED9 \0111\1EC1 thi th\1EED TOEIC chu\1EA9n 4 k\1EF9 n\0103ng%')::text,
           '1',
           ((SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01' AND description LIKE U&'B\1ED9 \0111\1EC1 thi th\1EED TOEIC chu\1EA9n 4 k\1EF9 n\0103ng%') = 1
            AND (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT01_%' AND explanation LIKE '%??%') = 0)
)
SELECT 'MOCK01_CHECK|' || chk || '|' || actual || '|' || expected || '|' ||
       CASE WHEN passed THEN 'PASS' ELSE 'FAIL' END
FROM checks
ORDER BY ord;
