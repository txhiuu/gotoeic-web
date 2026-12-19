package com.nhom5.toeicbackend.model;

public class Part {
    private Integer id;
    private String code;
    private String name;
    private String skill;
    private String description;
    private Integer defaultQuestionCount = 0;
    private Integer sortOrder = 0;

    public Part() {
    }

    public Part(Integer id, String code, String name, String skill, String description, Integer defaultQuestionCount, Integer sortOrder) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.skill = skill;
        this.description = description;
        this.defaultQuestionCount = defaultQuestionCount;
        this.sortOrder = sortOrder;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getDefaultQuestionCount() { return defaultQuestionCount; }
    public void setDefaultQuestionCount(Integer defaultQuestionCount) { this.defaultQuestionCount = defaultQuestionCount; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
