package com.nhom5.toeicbackend.service;

import com.nhom5.toeicbackend.model.User;
import java.util.Map;
import java.util.Optional;

/**
 * Tầng nghiệp vụ (Service Interface) cho Use Case Đăng nhập
 * Khớp với Sequence Diagram 1: Đăng nhập
 */
public interface DangNhapService {

    /**
     * Bước 4-7: Kiểm tra email, mật khẩu và trạng thái tài khoản
     * @return Map chứa thông tin người dùng và vai trò (role / vaiTro)
     */
    Map<String, Object> kiemTraDangNhap(String email, String matKhau);

    /**
     * Nghiệp vụ đăng ký tài khoản mới
     */
    Map<String, Object> dangKy(String email, String matKhau, String fullName);

    /**
     * Bước 5: Truy vấn người dùng theo email từ CSDL
     */
    Optional<User> getNGUOIDUNG(String email);

    /**
     * WP-4 (UC-13): Lấy thông tin hồ sơ tài khoản hiện tại (không chứa password)
     */
    Map<String, Object> getProfile(int userId);

    /**
     * WP-4 (UC-13): Cập nhật họ tên của người dùng (khóa email, không đổi role/isActive)
     */
    Map<String, Object> updateProfile(int userId, String fullName);

    /**
     * WP-4 (UC-14): Đổi mật khẩu sau khi xác thực mật khẩu hiện tại
     */
    Map<String, Object> changePassword(int userId, String currentPassword, String newPassword, String confirmPassword);

    /**
     * WP-4 (UC-05): Khởi tạo yêu cầu đặt lại mật khẩu với token hết hạn 15 phút
     */
    Map<String, Object> requestPasswordReset(String email, String appBaseUrl);

    /**
     * WP-4 (UC-05): Kiểm tra token đặt lại mật khẩu còn hiệu lực và chưa dùng
     */
    Map<String, Object> validateResetToken(String rawToken);

    /**
     * WP-4 (UC-05): Đặt lại mật khẩu mới bằng token dùng 1 lần và vô hiệu hóa token
     */
    Map<String, Object> resetPassword(String rawToken, String newPassword, String confirmPassword);
}

