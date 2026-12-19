package com.nhom5.toeicbackend.model;

import java.sql.Timestamp;

public class Stimulus {
    private Integer id;
    private String stimulusCode;
    private Integer partId;
    private String partCode;
    private String skill;
    private String stimulusType;
    private String title;
    private String contentText;
    private String documentsJson;
    private String translationVi;
    private String audioUrl;
    private String imageUrl;
    private String transcriptEn;
    private String transcriptVi;
    private Integer mediaAssetId;
    private Timestamp createdAt;

    public Stimulus() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getStimulusCode() { return stimulusCode; }
    public void setStimulusCode(String stimulusCode) { this.stimulusCode = stimulusCode; }

    public Integer getPartId() { return partId; }
    public void setPartId(Integer partId) { this.partId = partId; }

    public String getPartCode() { return partCode; }
    public void setPartCode(String partCode) { this.partCode = partCode; }

    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }

    public String getStimulusType() { return stimulusType; }
    public void setStimulusType(String stimulusType) { this.stimulusType = stimulusType; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContentText() { return contentText; }
    public void setContentText(String contentText) { this.contentText = contentText; }

    public String getDocumentsJson() { return documentsJson; }
    public void setDocumentsJson(String documentsJson) { this.documentsJson = documentsJson; }

    public String getTranslationVi() { return translationVi; }
    public void setTranslationVi(String translationVi) { this.translationVi = translationVi; }

    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getTranscriptEn() { return transcriptEn; }
    public void setTranscriptEn(String transcriptEn) { this.transcriptEn = transcriptEn; }

    public String getTranscriptVi() { return transcriptVi; }
    public void setTranscriptVi(String transcriptVi) { this.transcriptVi = transcriptVi; }

    public Integer getMediaAssetId() { return mediaAssetId; }
    public void setMediaAssetId(Integer mediaAssetId) { this.mediaAssetId = mediaAssetId; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
