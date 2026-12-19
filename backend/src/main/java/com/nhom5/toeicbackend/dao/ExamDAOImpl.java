package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Exam;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Repository
public class ExamDAOImpl implements ExamDAO {

    public static final String PROTECTED_MOCK_TEST_01_CODE = "GOTOEIC_MOCK_TEST_01";

    private static final String QUESTION_SKILL_SQL =
            "COALESCE(UPPER(p.skill), CASE "
                    + "WHEN UPPER(q.question_type) = 'SPEAKING' THEN 'SPEAKING' "
                    + "WHEN UPPER(q.question_type) = 'WRITING' THEN 'WRITING' "
                    + "WHEN LOWER(COALESCE(q.part, '')) LIKE 'part 1%' "
                    + "  OR LOWER(COALESCE(q.part, '')) LIKE 'part 2%' "
                    + "  OR LOWER(COALESCE(q.part, '')) LIKE 'part 3%' "
                    + "  OR LOWER(COALESCE(q.part, '')) LIKE 'part 4%' THEN 'LISTENING' "
                    + "ELSE 'READING' END)";

    private final JdbcTemplate jdbcTemplate;

    public ExamDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<Exam> findById(int id) {
        String sql = "SELECT * FROM exams WHERE id = ?";
        try {
            Exam exam = jdbcTemplate.queryForObject(sql, new BeanPropertyRowMapper<>(Exam.class), id);
            return Optional.ofNullable(exam);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Exam> findByExamCode(String examCode) {
        if (examCode == null || examCode.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM exams WHERE LOWER(exam_code) = ?";
        try {
            Exam exam = jdbcTemplate.queryForObject(
                    sql,
                    new BeanPropertyRowMapper<>(Exam.class),
                    examCode.trim().toLowerCase(Locale.ROOT)
            );
            return Optional.ofNullable(exam);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Exam> findAll() {
        String sql = "SELECT * FROM exams ORDER BY id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Exam.class));
    }

    @Override
    public List<Exam> findAllPublic() {
        String sql = "SELECT * FROM exams WHERE is_public = TRUE ORDER BY id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Exam.class));
    }

    @Override
    public List<Exam> findExamsByUserId(int userId) {
        String sql = "SELECT DISTINCT e.* FROM exams e "
                + "JOIN exam_results er ON e.id = er.exam_id "
                + "WHERE er.user_id = ? ORDER BY e.id ASC";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(Exam.class), userId);
    }

    @Override
    public List<Map<String, Object>> findAdminExamsPaged(
            String search, Boolean isPublic, String skill, int limit, int offset) {
        List<Object> params = new ArrayList<>();
        String where = buildAdminFilterWhere(search, isPublic, skill, params);
        String sql = "SELECT e.id, e.exam_code, e.title, e.description, e.duration_minutes, "
                + "e.is_public, e.created_by, e.created_at, "
                + "(SELECT COUNT(*) FROM exams_questions eq WHERE eq.exam_id = e.id) AS question_count, "
                + "(SELECT COUNT(*) FROM exam_sections es WHERE es.exam_id = e.id) AS section_count, "
                + "(SELECT COUNT(*) FROM exam_results er WHERE er.exam_id = e.id) AS result_count, "
                + "EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                + "       WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " = 'LISTENING') AS has_listening, "
                + "EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                + "       WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " = 'READING') AS has_reading, "
                + "EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                + "       WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " = 'SPEAKING') AS has_speaking, "
                + "EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                + "       WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " = 'WRITING') AS has_writing, "
                + "EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) = 'LISTENING') AS sec_listening, "
                + "EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) = 'READING') AS sec_reading, "
                + "EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) = 'SPEAKING') AS sec_speaking, "
                + "EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) = 'WRITING') AS sec_writing "
                + "FROM exams e "
                + where
                + " ORDER BY e.created_at DESC, e.id DESC LIMIT ? OFFSET ?";
        params.add(limit);
        params.add(offset);

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            String code = rs.getString("exam_code");
            m.put("id", rs.getInt("id"));
            m.put("examCode", code);
            m.put("title", rs.getString("title"));
            m.put("description", rs.getString("description"));
            m.put("durationMinutes", rs.getInt("duration_minutes"));
            m.put("isPublic", rs.getBoolean("is_public"));
            m.put("createdBy", rs.getObject("created_by"));
            m.put("createdAt", rs.getTimestamp("created_at"));
            m.put("questionCount", rs.getInt("question_count"));
            m.put("sectionCount", rs.getInt("section_count"));
            long resultCount = rs.getLong("result_count");
            m.put("resultCount", resultCount);
            m.put("hasResults", resultCount > 0);
            m.put("isProtectedMock01", PROTECTED_MOCK_TEST_01_CODE.equalsIgnoreCase(code));

            boolean hasL = rs.getBoolean("has_listening") || rs.getBoolean("sec_listening");
            boolean hasR = rs.getBoolean("has_reading") || rs.getBoolean("sec_reading");
            boolean hasS = rs.getBoolean("has_speaking") || rs.getBoolean("sec_speaking");
            boolean hasW = rs.getBoolean("has_writing") || rs.getBoolean("sec_writing");
            List<String> skills = new ArrayList<>();
            if (hasL) skills.add("LISTENING");
            if (hasR) skills.add("READING");
            if (hasS) skills.add("SPEAKING");
            if (hasW) skills.add("WRITING");
            m.put("skills", skills);

            boolean hasLr = hasL || hasR;
            boolean hasSw = hasS || hasW;
            m.put("skillGroup", (hasLr && hasSw) ? "both" : hasSw ? "sw" : "lr");
            return m;
        }, params.toArray());
    }

    @Override
    public long countAdminExams(String search, Boolean isPublic, String skill) {
        List<Object> params = new ArrayList<>();
        String where = buildAdminFilterWhere(search, isPublic, skill, params);
        String sql = "SELECT COUNT(*) FROM exams e " + where;
        Long count = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
        return count != null ? count : 0L;
    }

    private String buildAdminFilterWhere(String search, Boolean isPublic, String skill, List<Object> params) {
        StringBuilder where = new StringBuilder("WHERE 1=1");
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            where.append(" AND (LOWER(COALESCE(e.exam_code, '')) LIKE ? OR LOWER(e.title) LIKE ? OR LOWER(COALESCE(e.description, '')) LIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (isPublic != null) {
            where.append(" AND e.is_public = ?");
            params.add(isPublic);
        }
        if (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill.trim())) {
            String sUpper = skill.trim().toUpperCase(Locale.ROOT);
            if ("LR".equals(sUpper)) {
                where.append(" AND (EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) IN ('LISTENING','READING')) "
                        + "OR EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                        + "WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " IN ('LISTENING','READING')))");
            } else if ("SW".equals(sUpper)) {
                where.append(" AND (EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) IN ('SPEAKING','WRITING')) "
                        + "OR EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                        + "WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " IN ('SPEAKING','WRITING')))");
            } else {
                where.append(" AND (EXISTS(SELECT 1 FROM exam_sections es WHERE es.exam_id = e.id AND UPPER(es.skill) = ?) "
                        + "OR EXISTS(SELECT 1 FROM exams_questions eq JOIN questions q ON q.id = eq.question_id LEFT JOIN parts p ON p.id = q.part_id "
                        + "WHERE eq.exam_id = e.id AND " + QUESTION_SKILL_SQL + " = ?))");
                params.add(sUpper);
                params.add(sUpper);
            }
        }
        return where.toString();
    }

    @Override
    public int save(Exam exam) {
        String sql = "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, ?, ?, ?, ?)";
        boolean isPublic = exam.getIsPublic() == null || exam.getIsPublic();
        return jdbcTemplate.update(
                sql,
                exam.getTitle(),
                exam.getDescription(),
                exam.getDurationMinutes(),
                isPublic,
                exam.getCreatedBy(),
                exam.getExamCode()
        );
    }

    @Override
    public Exam saveAndReturn(Exam exam) {
        String sql = "INSERT INTO exams (title, description, duration_minutes, is_public, created_by, exam_code) VALUES (?, ?, ?, ?, ?, ?)";
        boolean isPublic = Boolean.TRUE.equals(exam.getIsPublic());
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[]{"id"});
            ps.setString(1, exam.getTitle());
            ps.setString(2, exam.getDescription());
            ps.setInt(3, exam.getDurationMinutes());
            ps.setBoolean(4, isPublic);
            if (exam.getCreatedBy() != null) {
                ps.setInt(5, exam.getCreatedBy());
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            if (exam.getExamCode() != null && !exam.getExamCode().isBlank()) {
                ps.setString(6, exam.getExamCode().trim());
            } else {
                ps.setNull(6, Types.VARCHAR);
            }
            return ps;
        }, keyHolder);

        Number key = null;
        Map<String, Object> keys = keyHolder.getKeys();
        if (keys != null) {
            Object idObj = keys.get("id") != null ? keys.get("id") : keys.get("ID");
            if (idObj instanceof Number n) {
                key = n;
            }
        }
        if (key == null && !keyHolder.getKeyList().isEmpty()) {
            Map<String, Object> row = keyHolder.getKeyList().get(0);
            Object idObj = row.get("id") != null ? row.get("id") : row.get("ID");
            if (idObj instanceof Number n) {
                key = n;
            } else if (row.size() == 1) {
                key = keyHolder.getKey();
            }
        }
        if (key != null) {
            return findById(key.intValue()).orElse(exam);
        }
        return exam;
    }

    @Override
    public int update(Exam exam) {
        String sql = "UPDATE exams SET title = ?, description = ?, duration_minutes = ?, is_public = ?, exam_code = ? WHERE id = ?";
        boolean isPublic = Boolean.TRUE.equals(exam.getIsPublic());
        String code = (exam.getExamCode() != null && !exam.getExamCode().isBlank()) ? exam.getExamCode().trim() : null;
        return jdbcTemplate.update(sql, exam.getTitle(), exam.getDescription(), exam.getDurationMinutes(), isPublic, code, exam.getId());
    }

    @Override
    public int updateVisibility(int examId, boolean isPublic) {
        return jdbcTemplate.update("UPDATE exams SET is_public = ? WHERE id = ?", isPublic, examId);
    }

    @Override
    public int delete(int id) {
        String sql = "DELETE FROM exams WHERE id = ?";
        return jdbcTemplate.update(sql, id);
    }

    @Override
    @Transactional
    public int deleteWithCleanup(int id) {
        jdbcTemplate.update("DELETE FROM exam_drafts WHERE exam_id = ?", id);
        jdbcTemplate.update("DELETE FROM exam_sections WHERE exam_id = ?", id);
        jdbcTemplate.update("DELETE FROM exams_questions WHERE exam_id = ?", id);
        return jdbcTemplate.update("DELETE FROM exams WHERE id = ?", id);
    }

    @Override
    public boolean hasExamResults(int examId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_results WHERE exam_id = ?",
                Integer.class,
                examId
        );
        return count != null && count > 0;
    }

    @Override
    public boolean hasDependentSubmissions(int examId) {
        if (hasExamResults(examId)) {
            return true;
        }
        Integer spk = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM speaking_submissions WHERE exam_id = ?",
                Integer.class,
                examId
        );
        if (spk != null && spk > 0) {
            return true;
        }
        Integer wrt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM writing_submissions WHERE exam_id = ?",
                Integer.class,
                examId
        );
        return wrt != null && wrt > 0;
    }
}
