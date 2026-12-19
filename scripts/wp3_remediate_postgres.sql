-- WP-3 Transactional Data Integrity Remediation
-- Fixes Question ID 3 (Ms. Johnson...) NULL Topic/Level without overwriting existing Admin values,
-- merges/removes unaccented duplicate "De thi thu TOEIC Full Test 01" ONLY if zero exam_results
-- and zero extra FK references exist, rolling back completely if any precondition fails.

BEGIN;

DO $$
DECLARE
    v_part5_id         INTEGER;
    v_topic_fin_id     INTEGER;
    v_level_inter_id   INTEGER;
    v_q3_count         INTEGER;
    v_q3_id            INTEGER;
    v_q3_part_before   INTEGER;
    v_q3_topic_before  INTEGER;
    v_q3_level_before  INTEGER;
    v_primary_count    INTEGER;
    v_primary_id       INTEGER;
    v_dup_count        INTEGER;
    v_dup_id           INTEGER;
    v_dup_results      INTEGER;
    v_unmerged         INTEGER;
    v_deleted          INTEGER;
    v_fk_rec           RECORD;
    v_fk_cnt           INTEGER;
    v_merged_links     INTEGER;
BEGIN
    SELECT id INTO v_part5_id FROM parts WHERE code = 'Part 5' LIMIT 1;
    SELECT id INTO v_topic_fin_id FROM topics WHERE name = 'Finance & Accounting' LIMIT 1;
    SELECT id INTO v_level_inter_id FROM levels WHERE name = 'Intermediate (455-650)' LIMIT 1;

    IF v_part5_id IS NULL THEN
        RAISE EXCEPTION 'Target Part "Part 5" does not exist in parts table -> ROLLBACK.';
    END IF;
    IF v_topic_fin_id IS NULL THEN
        RAISE EXCEPTION 'Target Topic "Finance & Accounting" does not exist in topics table -> ROLLBACK.';
    END IF;
    IF v_level_inter_id IS NULL THEN
        RAISE EXCEPTION 'Target Level "Intermediate (455-650)" does not exist in levels table -> ROLLBACK.';
    END IF;

    -- 1. Question Ms. Johnson remediation (preserve existing ID, content, and non-null values)
    SELECT COUNT(*) INTO v_q3_count
    FROM questions
    WHERE content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.';

    IF v_q3_count > 1 THEN
        RAISE EXCEPTION 'Found % rows matching Ms. Johnson question; expected 1 -> ROLLBACK.', v_q3_count;
    ELSIF v_q3_count = 1 THEN
        SELECT id, part_id, topic_id, level_id
        INTO v_q3_id, v_q3_part_before, v_q3_topic_before, v_q3_level_before
        FROM questions
        WHERE content = 'Ms. Johnson is responsible _______ preparing the quarterly financial report.';

        UPDATE questions
        SET part_id       = COALESCE(part_id, v_part5_id),
            question_type = COALESCE(NULLIF(question_type, ''), 'MCQ'),
            topic_id      = COALESCE(topic_id, v_topic_fin_id),
            level_id      = COALESCE(level_id, v_level_inter_id)
        WHERE id = v_q3_id
          AND (part_id IS NULL OR topic_id IS NULL OR level_id IS NULL);

        RAISE NOTICE 'Remediated Ms. Johnson question id=% (before: part_id=%, topic_id=%, level_id=%).',
            v_q3_id, v_q3_part_before, v_q3_topic_before, v_q3_level_before;
    ELSE
        RAISE NOTICE 'Ms. Johnson question not present; skipping Q3 classification fill.';
    END IF;

    -- 2. Safe conditional cleanup of unaccented duplicate "De thi thu TOEIC Full Test 01"
    SELECT COUNT(*), MIN(id) INTO v_primary_count, v_primary_id
    FROM exams
    WHERE title = 'Đề thi thử TOEIC Full Test 01';

    SELECT COUNT(*), MIN(id) INTO v_dup_count, v_dup_id
    FROM exams
    WHERE title = 'De thi thu TOEIC Full Test 01';

    IF v_dup_count = 0 THEN
        RAISE NOTICE 'No unaccented duplicate "De thi thu TOEIC Full Test 01" found. Nothing to clean.';
    ELSE
        IF v_primary_count <> 1 THEN
            RAISE EXCEPTION 'Expected exactly 1 primary accented exam "Đề thi thử TOEIC Full Test 01", found % -> ROLLBACK.', v_primary_count;
        END IF;
        IF v_dup_count <> 1 THEN
            RAISE EXCEPTION 'Expected exactly 1 unaccented duplicate "De thi thu TOEIC Full Test 01", found % -> ROLLBACK.', v_dup_count;
        END IF;
        IF v_dup_id = v_primary_id THEN
            RAISE EXCEPTION 'Primary exam ID and duplicate exam ID resolved identically (%) -> ROLLBACK.', v_primary_id;
        END IF;

        SELECT COUNT(*) INTO v_dup_results FROM exam_results WHERE exam_id = v_dup_id;
        IF v_dup_results > 0 THEN
            RAISE EXCEPTION 'Duplicate exam id=% has % exam_results records -> ROLLBACK.', v_dup_id, v_dup_results;
        END IF;

        FOR v_fk_rec IN
            SELECT n.nspname AS schema_name,
                   c.relname AS table_name,
                   a.attname AS column_name
            FROM pg_constraint con
            JOIN pg_class c ON c.oid = con.conrelid
            JOIN pg_namespace n ON n.oid = c.relnamespace
            JOIN pg_attribute a ON a.attrelid = con.conrelid AND a.attnum = con.conkey[1]
            WHERE con.confrelid = 'exams'::regclass
              AND con.contype = 'f'
              AND array_length(con.conkey, 1) = 1
              AND c.relname <> 'exams_questions'
        LOOP
            EXECUTE format('SELECT COUNT(*) FROM %I.%I WHERE %I = $1',
                           v_fk_rec.schema_name, v_fk_rec.table_name, v_fk_rec.column_name)
            INTO v_fk_cnt USING v_dup_id;

            IF v_fk_cnt > 0 THEN
                RAISE EXCEPTION 'Duplicate exam id=% is referenced by %.% (% rows) -> ROLLBACK.',
                    v_dup_id, v_fk_rec.table_name, v_fk_rec.column_name, v_fk_cnt;
            END IF;
        END LOOP;

        INSERT INTO exams_questions (exam_id, question_id, order_index)
        SELECT v_primary_id,
               eq.question_id,
               COALESCE((SELECT MAX(eq2.order_index) FROM exams_questions eq2 WHERE eq2.exam_id = v_primary_id), 0)
               + ROW_NUMBER() OVER (ORDER BY COALESCE(eq.order_index, eq.question_id), eq.question_id)::INTEGER
        FROM exams_questions eq
        WHERE eq.exam_id = v_dup_id
        ON CONFLICT (exam_id, question_id) DO NOTHING;

        GET DIAGNOSTICS v_merged_links = ROW_COUNT;

        SELECT COUNT(*) INTO v_unmerged
        FROM exams_questions eq
        WHERE eq.exam_id = v_dup_id
          AND NOT EXISTS (
              SELECT 1 FROM exams_questions eqp
              WHERE eqp.exam_id = v_primary_id AND eqp.question_id = eq.question_id
          );

        IF v_unmerged > 0 THEN
            RAISE EXCEPTION 'Failed to verify % merged links onto primary exam id=% -> ROLLBACK.',
                v_unmerged, v_primary_id;
        END IF;

        DELETE FROM exams_questions WHERE exam_id = v_dup_id;
        DELETE FROM exams WHERE id = v_dup_id;
        GET DIAGNOSTICS v_deleted = ROW_COUNT;

        IF v_deleted <> 1 THEN
            RAISE EXCEPTION 'Expected to delete 1 duplicate exam row, actually deleted % -> ROLLBACK.', v_deleted;
        END IF;

        RAISE NOTICE 'Deleted duplicate exam id=% after merging % links onto primary accented exam id=%.',
            v_dup_id, v_merged_links, v_primary_id;
    END IF;

    IF pg_get_serial_sequence('exams', 'id') IS NOT NULL THEN
        PERFORM setval(pg_get_serial_sequence('exams', 'id'), COALESCE((SELECT MAX(id) FROM exams), 1), true);
    END IF;
END $$;

COMMIT;
