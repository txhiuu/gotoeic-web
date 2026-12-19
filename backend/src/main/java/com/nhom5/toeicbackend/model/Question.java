package com.nhom5.toeicbackend.model;

import java.sql.Timestamp;

public class Question {
    private Integer id;
    private Integer examId;
    private String content;
    private String optionA;
    private String optionB;
    private String optionC;
    private String optionD;
    private String correctAnswer;
    private String explanation;
    private String part;
    private Integer partId;
    private String questionType = "MCQ";
    private String passageText;
    private String sampleAnswer;
    private String timeNote;
    private String keywords;
    private String audioUrl;
    private String imageUrl;
    private Integer topicId;
    private Integer levelId;
    private String questionCode;
    private Integer stimulusId;
    private Integer stimulusOrder;
    private Integer taskNumber;
    private Integer prepSeconds;
    private Integer responseSeconds;
    private Integer playLimit;
    private Boolean hideOptionsDuringTest = false;
    private Boolean hideContentDuringTest = false;
    private String transcriptEn;
    private String transcriptVi;
    private String translationVi;
    private String explanationDetail;
    private String rubric;
    private String stimulusCode;
    private String stimulusTitle;
    private String stimulusType;
    private String documentsJson;
    private String stimulusTranslationVi;
    private Timestamp createdAt;
    private String skill;
    private String topicName;
    private String levelName;
    private String ownAudioUrl;
    private String ownImageUrl;
    private String ownPassageText;
    private String ownTranscriptEn;
    private String ownTranscriptVi;
    private String stimulusAudioUrl;
    private String stimulusImageUrl;

    public Question() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getExamId() { return examId; }
    public void setExamId(Integer examId) { this.examId = examId; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getOptionA() { return optionA; }
    public void setOptionA(String optionA) { this.optionA = optionA; }

    public String getOptionB() { return optionB; }
    public void setOptionB(String optionB) { this.optionB = optionB; }

    public String getOptionC() { return optionC; }
    public void setOptionC(String optionC) { this.optionC = optionC; }

    public String getOptionD() { return optionD; }
    public void setOptionD(String optionD) { this.optionD = optionD; }

    public String getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(String correctAnswer) { this.correctAnswer = correctAnswer; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public String getPart() { return part; }
    public void setPart(String part) { this.part = part; }

    public Integer getPartId() { return partId; }
    public void setPartId(Integer partId) { this.partId = partId; }

    public String getQuestionType() { return questionType; }
    public void setQuestionType(String questionType) { this.questionType = questionType; }

    public String getPassageText() { return passageText; }
    public void setPassageText(String passageText) { this.passageText = passageText; }

    public String getSampleAnswer() { return sampleAnswer; }
    public void setSampleAnswer(String sampleAnswer) { this.sampleAnswer = sampleAnswer; }

    public String getTimeNote() { return timeNote; }
    public void setTimeNote(String timeNote) { this.timeNote = timeNote; }

    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }

    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }

    public Integer getLevelId() { return levelId; }
    public void setLevelId(Integer levelId) { this.levelId = levelId; }

    public String getQuestionCode() { return questionCode; }
    public void setQuestionCode(String questionCode) { this.questionCode = questionCode; }

    public Integer getStimulusId() { return stimulusId; }
    public void setStimulusId(Integer stimulusId) { this.stimulusId = stimulusId; }

    public Integer getStimulusOrder() { return stimulusOrder; }
    public void setStimulusOrder(Integer stimulusOrder) { this.stimulusOrder = stimulusOrder; }

    public Integer getTaskNumber() { return taskNumber; }
    public void setTaskNumber(Integer taskNumber) { this.taskNumber = taskNumber; }

    public Integer getPrepSeconds() { return prepSeconds; }
    public void setPrepSeconds(Integer prepSeconds) { this.prepSeconds = prepSeconds; }

    public Integer getResponseSeconds() { return responseSeconds; }
    public void setResponseSeconds(Integer responseSeconds) { this.responseSeconds = responseSeconds; }

    public Integer getPlayLimit() { return playLimit; }
    public void setPlayLimit(Integer playLimit) { this.playLimit = playLimit; }

    public Boolean getHideOptionsDuringTest() { return hideOptionsDuringTest; }
    public void setHideOptionsDuringTest(Boolean hideOptionsDuringTest) { this.hideOptionsDuringTest = hideOptionsDuringTest; }

    public Boolean getHideContentDuringTest() { return hideContentDuringTest; }
    public void setHideContentDuringTest(Boolean hideContentDuringTest) { this.hideContentDuringTest = hideContentDuringTest; }

    public String getTranscriptEn() { return transcriptEn; }
    public void setTranscriptEn(String transcriptEn) { this.transcriptEn = transcriptEn; }

    public String getTranscriptVi() { return transcriptVi; }
    public void setTranscriptVi(String transcriptVi) { this.transcriptVi = transcriptVi; }

    public String getTranslationVi() { return translationVi; }
    public void setTranslationVi(String translationVi) { this.translationVi = translationVi; }

    public String getExplanationDetail() { return explanationDetail; }
    public void setExplanationDetail(String explanationDetail) { this.explanationDetail = explanationDetail; }

    public String getRubric() { return rubric; }
    public void setRubric(String rubric) { this.rubric = rubric; }

    public String getStimulusCode() { return stimulusCode; }
    public void setStimulusCode(String stimulusCode) { this.stimulusCode = stimulusCode; }

    public String getStimulusTitle() { return stimulusTitle; }
    public void setStimulusTitle(String stimulusTitle) { this.stimulusTitle = stimulusTitle; }

    public String getStimulusType() { return stimulusType; }
    public void setStimulusType(String stimulusType) { this.stimulusType = stimulusType; }

    public String getDocumentsJson() { return documentsJson; }
    public void setDocumentsJson(String documentsJson) { this.documentsJson = documentsJson; }

    public String getStimulusTranslationVi() { return stimulusTranslationVi; }
    public void setStimulusTranslationVi(String stimulusTranslationVi) { this.stimulusTranslationVi = stimulusTranslationVi; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
