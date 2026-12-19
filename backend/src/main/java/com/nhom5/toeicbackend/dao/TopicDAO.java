package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Topic;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TopicDAO {
    List<Topic> findAll();
    List<Map<String, Object>> findAllWithUsageCounts(String search);
    Optional<Topic> findById(int id);
    Optional<Topic> findByName(String name);
    Topic save(Topic topic);
    int update(Topic topic);
    boolean hasReferences(int topicId);
    int deleteById(int topicId);
}
