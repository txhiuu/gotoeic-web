package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Level;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface LevelDAO {
    List<Level> findAll();
    List<Map<String, Object>> findAllWithUsageCounts();
    Optional<Level> findById(int id);
    Optional<Level> findByName(String name);
    Level save(Level level);
    int update(Level level);
    boolean hasReferences(int levelId);
    int deleteById(int levelId);
}
