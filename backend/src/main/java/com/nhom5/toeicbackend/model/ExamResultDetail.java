package com.nhom5.toeicbackend.model;

public class ExamResultDetail {
    private int id;
    private int resultId;
    private int questionId;
    private String selectedAnswer;
    private Boolean isCorrect;
    private boolean isFlagged;
    private String responseText;
    private String audioResponseUrl;
    private String questionType;
    private String gradingStatus = "GRADED";
    private Integer wordCount;
    private Integer recordingDurationSeconds;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getResultId() { return resultId; }
    public void setResultId(int resultId) { this.resultId = resultId; }

    public int getQuestionId() { return questionId; }
    public void setQuestionId(int questionId) { this.questionId = questionId; }

    public String getSelectedAnswer() { return selectedAnswer; }
    public void setSelectedAnswer(String selectedAnswer) { this.selectedAnswer = selectedAnswer; }

    public Boolean getCorrectObj() { return isCorrect; }
    public boolean isCorrect() { return Boolean.TRUE.equals(isCorrect); }
    public void setCorrect(Boolean correct) { isCorrect = correct; }

    public boolean isFlagged() { return isFlagged; }
    public void setFlagged(boolean flagged) { isFlagged = flagged; }

    public String getResponseText() { return responseText; }
    public void setResponseText(String responseText) { this.responseText = responseText; }

    public String getAudioResponseUrl() { return audioResponseUrl; }
    public void setAudioResponseUrl(String audioResponseUrl) { this.audioResponseUrl = audioResponseUrl; }

    public String getQuestionType() { return questionType; }
    public void setQuestionType(String questionType) { this.questionType = questionType; }

    public String getGradingStatus() { return gradingStatus; }
    public void setGradingStatus(String gradingStatus) { this.gradingStatus = gradingStatus; }

    public Integer getWordCount() { return wordCount; }
    public void setWordCount(Integer wordCount) { this.wordCount = wordCount; }

    public Integer getRecordingDurationSeconds() { return recordingDurationSeconds; }
    public void setRecordingDurationSeconds(Integer recordingDurationSeconds) { this.recordingDurationSeconds = recordingDurationSeconds; }
}
