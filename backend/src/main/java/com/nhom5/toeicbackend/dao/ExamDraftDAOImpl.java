package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.ExamDraft;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class ExamDraftDAOImpl implements ExamDraftDAO {

    private final JdbcTemplate jdbcTemplate;

    public ExamDraftDAOImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public ExamDraft upsert(ExamDraft draft) {
        Optional<ExamDraft> existing = findByUserExamAndKey(draft.getUserId(), draft.getExamId(), draft.getDraftKey());
        if (existing.isPresent()) {
            jdbcTemplate.update(
                    "UPDATE exam_drafts SET skill = ?, section_mode = ?, selected_parts = ?, answers_json = ?, flagged_json = ?, current_index = ?, remaining_seconds = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    draft.getSkill(), draft.getSectionMode(), draft.getSelectedParts(),
                    draft.getAnswersJson(), draft.getFlaggedJson(),
                    draft.getCurrentIndex() != null ? draft.getCurrentIndex() : 0,
                    draft.getRemainingSeconds(),
                    existing.get().getId()
            );
            return findByUserExamAndKey(draft.getUserId(), draft.getExamId(), draft.getDraftKey()).orElse(draft);
        }
        jdbcTemplate.update(
                "INSERT INTO exam_drafts (user_id, exam_id, draft_key, skill, section_mode, selected_parts, answers_json, flagged_json, current_index, remaining_seconds) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                draft.getUserId(), draft.getExamId(), draft.getDraftKey(), draft.getSkill(),
                draft.getSectionMode(), draft.getSelectedParts(), draft.getAnswersJson(),
                draft.getFlaggedJson(),
                draft.getCurrentIndex() != null ? draft.getCurrentIndex() : 0,
                draft.getRemainingSeconds()
        );
        return findByUserExamAndKey(draft.getUserId(), draft.getExamId(), draft.getDraftKey()).orElse(draft);
    }

    @Override
    public Optional<ExamDraft> findByUserExamAndKey(int userId, int examId, String draftKey) {
        try {
            ExamDraft found = jdbcTemplate.queryForObject(
                    "SELECT * FROM exam_drafts WHERE user_id = ? AND exam_id = ? AND draft_key = ?",
                    new BeanPropertyRowMapper<>(ExamDraft.class),
                    userId, examId, draftKey
            );
            return Optional.ofNullable(found);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public void deleteByUserExamAndKey(int userId, int examId, String draftKey) {
        jdbcTemplate.update(
                "DELETE FROM exam_drafts WHERE user_id = ? AND exam_id = ? AND draft_key = ?",
                userId, examId, draftKey
        );
    }
}
