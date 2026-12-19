package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.ExamSection;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Repository
public class ExamSectionDAOImpl implements ExamSectionDAO {

    private final JdbcTemplate jdbcTemplate;

    public ExamSectionDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ExamSection> findByExamId(int examId) {
        String sql = "SELECT * FROM exam_sections WHERE exam_id = ? ORDER BY sort_order ASC, id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(ExamSection.class), examId);
    }

    @Override
    @Transactional
    public void replaceSections(int examId, List<ExamSection> sections) {
        jdbcTemplate.update("DELETE FROM exam_sections WHERE exam_id = ?", examId);
        Map<String, Integer> skillCounts = countAssignedQuestionsBySkill(examId);
        if (sections != null) {
            String insertSql = "INSERT INTO exam_sections "
                    + "(exam_id, skill, title, description, duration_minutes, question_count, sort_order) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            for (ExamSection sec : sections) {
                String normSkill = sec.getSkill().toUpperCase(Locale.ROOT);
                int qCount = skillCounts.getOrDefault(normSkill, 0);
                int sortOrder = sec.getSortOrder() != null ? sec.getSortOrder() : 1;
                jdbcTemplate.update(
                        insertSql,
                        examId,
                        normSkill,
                        sec.getTitle(),
                        sec.getDescription(),
                        sec.getDurationMinutes(),
                        qCount,
                        sortOrder
                );
            }
        }
    }

    @Override
    public Map<String, Integer> countAssignedQuestionsBySkill(int examId) {
        String sql = "SELECT COALESCE(UPPER(p.skill), CASE "
                + "  WHEN UPPER(q.question_type) = 'SPEAKING' THEN 'SPEAKING' "
                + "  WHEN UPPER(q.question_type) = 'WRITING' THEN 'WRITING' "
                + "  WHEN LOWER(COALESCE(q.part, '')) LIKE 'part 1%' "
                + "    OR LOWER(COALESCE(q.part, '')) LIKE 'part 2%' "
                + "    OR LOWER(COALESCE(q.part, '')) LIKE 'part 3%' "
                + "    OR LOWER(COALESCE(q.part, '')) LIKE 'part 4%' THEN 'LISTENING' "
                + "  ELSE 'READING' END) AS resolved_skill, COUNT(*) AS cnt "
                + "FROM exams_questions eq "
                + "JOIN questions q ON q.id = eq.question_id "
                + "LEFT JOIN parts p ON p.id = q.part_id "
                + "WHERE eq.exam_id = ? "
                + "GROUP BY resolved_skill";

        Map<String, Integer> map = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbcTemplate.queryForList(sql, examId)) {
            Object rawSkill = row.get("RESOLVED_SKILL") != null ? row.get("RESOLVED_SKILL") : row.get("resolved_skill");
            Object rawCnt = row.get("CNT") != null ? row.get("CNT") : row.get("cnt");
            if (rawSkill != null && rawCnt instanceof Number n) {
                map.put(String.valueOf(rawSkill).toUpperCase(Locale.ROOT), n.intValue());
            }
        }
        return map;
    }

    @Override
    @Transactional
    public void syncSectionQuestionCounts(int examId) {
        List<ExamSection> sections = findByExamId(examId);
        if (sections.isEmpty()) {
            return;
        }
        Map<String, Integer> skillCounts = countAssignedQuestionsBySkill(examId);
        for (ExamSection sec : sections) {
            int count = skillCounts.getOrDefault(sec.getSkill().toUpperCase(Locale.ROOT), 0);
            jdbcTemplate.update(
                    "UPDATE exam_sections SET question_count = ? WHERE id = ?",
                    count,
                    sec.getId()
            );
        }
    }
}
