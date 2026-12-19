package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Stimulus;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface StimulusDAO {
    Optional<Stimulus> findById(int id);
    Optional<Stimulus> findByCode(String stimulusCode);
    List<Stimulus> findByIds(Collection<Integer> ids);
    List<Stimulus> findByExamId(int examId);
    List<Map<String, Object>> findAdminStimuli(String search, String skill, Integer partId, String stimulusType, int limit, int offset);
    long countAdminStimuli(String search, String skill, Integer partId, String stimulusType);
    List<Map<String, Object>> findLinkedQuestions(int stimulusId);
    Stimulus save(Stimulus stimulus);
    int update(Stimulus stimulus);
    boolean hasLinkedQuestions(int stimulusId);
    int deleteById(int stimulusId);
}
