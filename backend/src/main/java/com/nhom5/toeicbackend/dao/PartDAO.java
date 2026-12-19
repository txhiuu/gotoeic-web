package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Part;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PartDAO {
    List<Part> findAll();
    List<Map<String, Object>> findAllWithUsageCounts();
    Optional<Part> findById(int id);
    Optional<Part> findByCode(String code);
    List<Part> findBySkill(String skill);
    Part save(Part part);
    int update(Part part, String previousCode);
    boolean hasReferences(int partId);
    int deleteById(int partId);
}
