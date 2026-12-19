-- READ-ONLY VERIFICATION for GoToeic Mock Test 03 (LR & SW) and Mock Test 04 (LR & SW)
-- Does NOT modify any table or row. Safe to execute repeatedly against toeic_web_qa.

SELECT 'MT0304_CHECK|' || check_name || '|' || actual_val || '|' || expected_val || '|' ||
       CASE WHEN actual_val = expected_val THEN 'PASS' ELSE 'FAIL' END AS result_line
FROM (
    SELECT 1 AS ord, 'mt03_lr_exists_private' AS check_name,
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_03_LR' AND COALESCE(is_public, TRUE) = FALSE)::text AS actual_val,
           '1' AS expected_val
    UNION ALL
    SELECT 2, 'mt03_sw_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_03_SW' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 3, 'mt04_lr_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_04_LR' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 4, 'mt04_sw_exists_private',
           (SELECT COUNT(*) FROM exams WHERE exam_code = 'GOTOEIC_MOCK_TEST_04_SW' AND COALESCE(is_public, TRUE) = FALSE)::text,
           '1'
    UNION ALL
    SELECT 5, 'mt03_04_sections_count',
           (SELECT COUNT(*) FROM exam_sections es JOIN exams e ON e.id = es.exam_id WHERE e.exam_code IN ('GOTOEIC_MOCK_TEST_03_LR','GOTOEIC_MOCK_TEST_03_SW','GOTOEIC_MOCK_TEST_04_LR','GOTOEIC_MOCK_TEST_04_SW'))::text,
           '8'
    UNION ALL
    SELECT 6, 'mt03_lr_questions_200',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_03_LR')::text,
           '200'
    UNION ALL
    SELECT 7, 'mt03_sw_tasks_19',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_03_SW')::text,
           '19'
    UNION ALL
    SELECT 8, 'mt04_lr_questions_200',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_04_LR')::text,
           '200'
    UNION ALL
    SELECT 9, 'mt04_sw_tasks_19',
           (SELECT COUNT(*) FROM exams_questions eq JOIN exams e ON e.id = eq.exam_id WHERE e.exam_code = 'GOTOEIC_MOCK_TEST_04_SW')::text,
           '19'
    UNION ALL
    SELECT 10, 'mt03_questions_total',
           (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT03_%')::text,
           '219'
    UNION ALL
    SELECT 11, 'mt04_questions_total',
           (SELECT COUNT(*) FROM questions WHERE question_code LIKE 'MT04_%')::text,
           '219'
    UNION ALL
    SELECT 12, 'mt03_stimuli_count',
           (SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT03_%')::text,
           '42'
    UNION ALL
    SELECT 13, 'mt04_stimuli_count',
           (SELECT COUNT(*) FROM stimuli WHERE stimulus_code LIKE 'MT04_%')::text,
           '42'
    UNION ALL
    SELECT 14, 'mt03_media_total',
           (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT03_%')::text,
           '73'
    UNION ALL
    SELECT 15, 'mt03_media_img13_aud60',
           ((SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT03_%' AND media_type = 'IMAGE')::text || '/' || (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT03_%' AND media_type = 'AUDIO')::text),
           '13/60'
    UNION ALL
    SELECT 16, 'mt04_media_total',
           (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT04_%')::text,
           '73'
    UNION ALL
    SELECT 17, 'mt04_media_img13_aud60',
           ((SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT04_%' AND media_type = 'IMAGE')::text || '/' || (SELECT COUNT(*) FROM media_assets WHERE asset_code LIKE 'MT04_%' AND media_type = 'AUDIO')::text),
           '13/60'
    UNION ALL
    SELECT 18, 'mt03_04_no_missing_refs',
           (SELECT COUNT(*) FROM questions q WHERE (q.question_code LIKE 'MT03_%' OR q.question_code LIKE 'MT04_%') AND (q.part_id IS NULL OR q.topic_id IS NULL OR q.level_id IS NULL))::text,
           '0'
    UNION ALL
    SELECT 19, 'mt03_04_no_dup_contents',
           (
               ((SELECT COUNT(*) FROM questions WHERE (question_code LIKE 'MT03_%' OR question_code LIKE 'MT04_%') AND part <> 'Part 1' AND content NOT LIKE 'Write ONE sentence that is based on a picture%')
                - (SELECT COUNT(DISTINCT LOWER(TRIM(content))) FROM questions WHERE (question_code LIKE 'MT03_%' OR question_code LIKE 'MT04_%') AND part <> 'Part 1' AND content NOT LIKE 'Write ONE sentence that is based on a picture%'))
               + (SELECT COUNT(*) FROM (
                   SELECT LOWER(TRIM(content)) FROM questions WHERE (question_code LIKE 'MT03_%' OR question_code LIKE 'MT04_%') AND part <> 'Part 1' AND content NOT LIKE 'Write ONE sentence that is based on a picture%'
                   INTERSECT
                   SELECT LOWER(TRIM(content)) FROM questions WHERE COALESCE(question_code, '') NOT LIKE 'MT03_%' AND COALESCE(question_code, '') NOT LIKE 'MT04_%' AND part <> 'Part 1' AND content NOT LIKE 'Write ONE sentence that is based on a picture%'
               ) x)
           )::text,
           '0'
    UNION ALL
    SELECT 20, 'mt03_04_no_dup_transcripts',
           (
               ((SELECT COUNT(*) FROM stimuli WHERE (stimulus_code LIKE 'MT03_%' OR stimulus_code LIKE 'MT04_%') AND transcript_en IS NOT NULL)
                - (SELECT COUNT(DISTINCT LOWER(TRIM(transcript_en))) FROM stimuli WHERE (stimulus_code LIKE 'MT03_%' OR stimulus_code LIKE 'MT04_%') AND transcript_en IS NOT NULL))
               + (SELECT COUNT(*) FROM (
                   SELECT LOWER(TRIM(transcript_en)) FROM stimuli WHERE (stimulus_code LIKE 'MT03_%' OR stimulus_code LIKE 'MT04_%') AND transcript_en IS NOT NULL
                   INTERSECT
                   SELECT LOWER(TRIM(transcript_en)) FROM stimuli WHERE stimulus_code NOT LIKE 'MT03_%' AND stimulus_code NOT LIKE 'MT04_%' AND transcript_en IS NOT NULL
               ) t)
           )::text,
           '0'
    UNION ALL
    SELECT 21, 'mt03_04_no_dup_passages',
           (
               ((SELECT COUNT(*) FROM stimuli WHERE (stimulus_code LIKE 'MT03_%' OR stimulus_code LIKE 'MT04_%') AND content_text IS NOT NULL)
                - (SELECT COUNT(DISTINCT LOWER(TRIM(content_text))) FROM stimuli WHERE (stimulus_code LIKE 'MT03_%' OR stimulus_code LIKE 'MT04_%') AND content_text IS NOT NULL))
               + (SELECT COUNT(*) FROM (
                   SELECT LOWER(TRIM(content_text)) FROM stimuli WHERE (stimulus_code LIKE 'MT03_%' OR stimulus_code LIKE 'MT04_%') AND content_text IS NOT NULL
                   INTERSECT
                   SELECT LOWER(TRIM(content_text)) FROM stimuli WHERE stimulus_code NOT LIKE 'MT03_%' AND stimulus_code NOT LIKE 'MT04_%' AND content_text IS NOT NULL
               ) p)
           )::text,
           '0'
    UNION ALL
    SELECT 22, 'mt01_mt02_split_intact',
           (SELECT COUNT(*) FROM exams WHERE exam_code IN ('GOTOEIC_MOCK_TEST_01_LR', 'GOTOEIC_MOCK_TEST_01_SW', 'GOTOEIC_MOCK_TEST_02_LR', 'GOTOEIC_MOCK_TEST_02_SW'))::text,
           '4'
    UNION ALL
    SELECT 23, 'duplicate_codes_check',
           (
               (SELECT COUNT(*) FROM (SELECT question_code FROM questions WHERE question_code IS NOT NULL GROUP BY question_code HAVING COUNT(*) > 1) qx)
               + (SELECT COUNT(*) FROM (SELECT exam_code FROM exams WHERE exam_code IS NOT NULL GROUP BY exam_code HAVING COUNT(*) > 1) ex)
               + (SELECT COUNT(*) FROM (SELECT stimulus_code FROM stimuli WHERE stimulus_code IS NOT NULL GROUP BY stimulus_code HAVING COUNT(*) > 1) sx)
               + (SELECT COUNT(*) FROM (SELECT asset_code FROM media_assets WHERE asset_code IS NOT NULL GROUP BY asset_code HAVING COUNT(*) > 1) mx)
           )::text,
           '0'
    UNION ALL
    SELECT 24, 'orphan_exams_questions',
           (SELECT COUNT(*) FROM exams_questions eq LEFT JOIN exams e ON e.id = eq.exam_id LEFT JOIN questions q ON q.id = eq.question_id WHERE e.id IS NULL OR q.id IS NULL)::text,
           '0'
) checks
ORDER BY ord;
