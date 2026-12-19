package com.nhom5.toeicbackend.model;

import java.sql.Timestamp;

public class ExamResult {
    private int id;
    private int userId;
    private int examId;
    private double score;
    private int totalCorrect;
    private int totalQuestions;
    private Timestamp submittedAt;
    private String examType = "MOCK";
    private String status = "SUBMITTED";
    private Timestamp startedAt;
    private Integer durationSeconds;
    private String part;
    private Integer topicId;
    private Integer levelId;
    private String submissionId;
    private String skill;
    private String sectionMode = "FULL_TEST";
    private String selectedParts;
    private Integer correctListening;
    private Integer totalListening;
    private Integer correctReading;
    private Integer totalReading;
    private Integer listeningToeicScore;
    private Integer readingToeicScore;

    public ExamResult() {}

    public ExamResult(int id, int userId, int examId, double score, int totalCorrect, int totalQuestions, Timestamp submittedAt) {
        this.id = id;
        this.userId = userId;
        this.examId = examId;
        this.score = score;
        this.totalCorrect = totalCorrect;
        this.totalQuestions = totalQuestions;
        this.submittedAt = submittedAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public int getExamId() { return examId; }
    public void setExamId(int examId) { this.examId = examId; }
    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }
    public int getTotalCorrect() { return totalCorrect; }
    public void setTotalCorrect(int totalCorrect) { this.totalCorrect = totalCorrect; }
    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }
    public Timestamp getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Timestamp submittedAt) { this.submittedAt = submittedAt; }
    public String getExamType() { return examType; }
    public void setExamType(String examType) { this.examType = examType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Timestamp getStartedAt() { return startedAt; }
    public void setStartedAt(Timestamp startedAt) { this.startedAt = startedAt; }
    public Integer getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Integer durationSeconds) { this.durationSeconds = durationSeconds; }
    public String getPart() { return part; }
    public void setPart(String part) { this.part = part; }
    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }
    public Integer getLevelId() { return levelId; }
    public void setLevelId(Integer levelId) { this.levelId = levelId; }
    public String getSubmissionId() { return submissionId; }
    public void setSubmissionId(String submissionId) { this.submissionId = submissionId; }
    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }
    public String getSectionMode() { return sectionMode; }
    public void setSectionMode(String sectionMode) { this.sectionMode = sectionMode; }
    public String getSelectedParts() { return selectedParts; }
    public void setSelectedParts(String selectedParts) { this.selectedParts = selectedParts; }
    public Integer getCorrectListening() { return correctListening; }
    public void setCorrectListening(Integer correctListening) { this.correctListening = correctListening; }
    public Integer getTotalListening() { return totalListening; }
    public void setTotalListening(Integer totalListening) { this.totalListening = totalListening; }
    public Integer getCorrectReading() { return correctReading; }
    public void setCorrectReading(Integer correctReading) { this.correctReading = correctReading; }
    public Integer getTotalReading() { return totalReading; }
    public void setTotalReading(Integer totalReading) { this.totalReading = totalReading; }
    public Integer getListeningToeicScore() { return listeningToeicScore; }
    public void setListeningToeicScore(Integer listeningToeicScore) { this.listeningToeicScore = listeningToeicScore; }
    public Integer getReadingToeicScore() { return readingToeicScore; }
    public void setReadingToeicScore(Integer readingToeicScore) { this.readingToeicScore = readingToeicScore; }

    // Aliases khớp với Class Diagram
    public int getUser_id() { return userId; }
    public void setUser_id(int user_id) { this.userId = user_id; }
    public int getExam_id() { return examId; }
    public void setExam_id(int exam_id) { this.examId = exam_id; }
    public int getTotal_correct() { return totalCorrect; }
    public void setTotal_correct(int total_correct) { this.totalCorrect = total_correct; }
    public int getTotal_questions() { return totalQuestions; }
    public void setTotal_questions(int total_questions) { this.totalQuestions = total_questions; }
    public Timestamp getSubmitted_at() { return submittedAt; }
    public void setSubmitted_at(Timestamp submitted_at) { this.submittedAt = submitted_at; }
}
