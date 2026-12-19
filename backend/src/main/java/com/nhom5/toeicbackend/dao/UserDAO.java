package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.User;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface UserDAO {

    boolean checkLogin(String email, String password);

    boolean registerUser(String email, String password, String fullName);

    Optional<User> getNGUOIDUNG(String email);

    Optional<User> findById(int id);

    List<User> findAll();

    List<User> findAdminUsers(String search, String role, Boolean isActive, int limit, int offset);

    long countAdminUsers(String search, String role, Boolean isActive);

    Map<String, Long> getAdminUserSummary();

    int updateActiveStatus(int id, boolean isActive);

    int save(User user);

    int update(User user);

    int updateProfile(int id, String fullName);

    int updatePassword(int id, String rawNewPassword);

    int saveResetToken(int id, String resetTokenHash, java.sql.Timestamp expiresAt);

    Optional<User> findByResetTokenHash(String resetTokenHash);

    boolean consumeResetTokenAndUpdatePassword(String resetTokenHash, String rawNewPassword, java.sql.Timestamp now);

    int delete(int id);
}
