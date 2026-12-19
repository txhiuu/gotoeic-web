package com.nhom5.toeicbackend.model;

import java.sql.Timestamp;

public class ExamDraft {
    private Integer id;
    private Integer userId;
    private Integer examId;
    private String draftKey;
    private String skill;
    private String sectionMode;
    private String selectedParts;
    private String answersJson;
    private String flaggedJson;
    private Integer currentIndex;
    private Integer remainingSeconds;
    private Timestamp updatedAt;

    public ExamDraft() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }

    public Integer getExamId() { return examId; }
    public void setExamId(Integer examId) { this.examId = examId; }

    public String getDraftKey() { return draftKey; }
    public void setDraftKey(String draftKey) { this.draftKey = draftKey; }

    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }

    public String getSectionMode() { return sectionMode; }
    public void setSectionMode(String sectionMode) { this.sectionMode = sectionMode; }

    public String getSelectedParts() { return selectedParts; }
    public void setSelectedParts(String selectedParts) { this.selectedParts = selectedParts; }

    public String getAnswersJson() { return answersJson; }
    public void setAnswersJson(String answersJson) { this.answersJson = answersJson; }

    public String getFlaggedJson() { return flaggedJson; }
    public void setFlaggedJson(String flaggedJson) { this.flaggedJson = flaggedJson; }

    public Integer getCurrentIndex() { return currentIndex; }
    public void setCurrentIndex(Integer currentIndex) { this.currentIndex = currentIndex; }

    public Integer getRemainingSeconds() { return remainingSeconds; }
    public void setRemainingSeconds(Integer remainingSeconds) { this.remainingSeconds = remainingSeconds; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
