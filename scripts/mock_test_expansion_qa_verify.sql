-- READ-ONLY VERIFICATION for GoToeic Mock Test 01 Split (LR/SW) + Mock Test 02 (LR/SW)
-- Does NOT modify any table or row. Safe to execute repeatedly against toeic_web_qa.

SELECT 'EXP_CHECK|' || check_name || '|' || actual_val || '|' || expected_val || '|' ||
       CASE WHEN actual_val = expected_val THEN 'PASS' ELSE 'FAIL' END AS result_line
FROM (
    SELECT 1 AS ord, 'orig_mt01_exists' AS check_name,
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01')::text AS actual_val,
           '1' AS expected_val
    UNION ALL
    SELECT 2, 'orig_mt01_archived',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 3, 'orig_mt01_links_intact',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_01')::text,
           '219'
    UNION ALL
    SELECT 4, 'mt01_lr_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01_LR' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 5, 'mt01_lr_sections',
           (SELECT COUNT(*) FROM exam_sections es JOIN exams e ON e.id = es.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_01_LR')::text,
           '2'
    UNION ALL
    SELECT 6, 'mt01_lr_links',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_01_LR')::text,
           '200'
    UNION ALL
    SELECT 7, 'mt01_sw_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_01_SW' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 8, 'mt01_sw_sections',
           (SELECT COUNT(*) FROM exam_sections es JOIN exams e ON e.id = es.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_01_SW')::text,
           '2'
    UNION ALL
    SELECT 9, 'mt01_sw_links',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_01_SW')::text,
           '19'
    UNION ALL
    SELECT 10, 'mt02_lr_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_02_LR' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 11, 'mt02_lr_sections',
           (SELECT COUNT(*) FROM exam_sections es JOIN exams e ON e.id = es.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_02_LR')::text,
           '2'
    UNION ALL
    SELECT 12, 'mt02_lr_links',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_02_LR')::text,
           '200'
    UNION ALL
    SELECT 13, 'mt02_sw_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_02_SW' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 14, 'mt02_sw_sections',
           (SELECT COUNT(*) FROM exam_sections es JOIN exams e ON e.id = es.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_02_SW')::text,
           '2'
    UNION ALL
    SELECT 15, 'mt02_sw_links',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_02_SW')::text,
           '19'
    UNION ALL
    SELECT 16, 'mt02_questions_count',
           (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT02_%')::text,
           '219'
    UNION ALL
    SELECT 17, 'mt02_stimuli_count',
           (SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT02_%')::text,
           '42'
    UNION ALL
    SELECT 18, 'mt02_media_count',
           (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT02_%')::text,
           '73'
    UNION ALL
    SELECT 19, 'mt02_media_images_count',
           (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT02_%' AND media_type = 'IMAGE')::text,
           '13'
    UNION ALL
    SELECT 20, 'mt02_media_audio_count',
           (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT02_%' AND media_type = 'AUDIO')::text,
           '60'
    UNION ALL
    SELECT 21, 'mt02_no_missing_refs',
           (SELECT COUNT(*) FROM questions q WHERE q.question_code LIKE 'MT02_%' AND (q.part_id IS NULL OR q.topic_id IS NULL OR q.level_id IS NULL))::text,
           '0'
    UNION ALL
    SELECT 22, 'mt02_lr_sw_no_cross_overlap',
           (SELECT COUNT(*) FROM (
               SELECT eq.question_id FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_02_LR'
               INTERSECT
               SELECT eq.question_id FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_02_SW'
           ) x)::text,
           '0'
    UNION ALL
    SELECT 23, 'duplicate_question_codes',
           (SELECT COUNT(*) FROM (SELECT question_code FROM questions WHERE question_code IS NOT NULL GROUP BY question_code HAVING COUNT(*) > 1) x)::text,
           '0'
    UNION ALL
    SELECT 24, 'duplicate_exam_codes',
           (SELECT COUNT(*) FROM (SELECT exam_code FROM exams WHERE exam_code IS NOT NULL GROUP BY exam_code HAVING COUNT(*) > 1) x)::text,
           '0'
    UNION ALL
    SELECT 25, 'orphan_exams_questions',
           (SELECT COUNT(*) FROM exams_questions eq LEFT JOIN exams e ON e.id = eq.exam_id LEFT JOIN questions q ON q.id = eq.question_id WHERE e.id IS NULL OR q.id IS NULL)::text,
           '0'
) checks
ORDER BY ord;
