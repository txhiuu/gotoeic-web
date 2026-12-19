package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.config.AuthSessionHelper;
import com.nhom5.toeicbackend.service.DangNhapService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller đại diện cho Use Case Đăng nhập
 * Khớp với Sequence Diagram 1 và đồng bộ HttpSession + khóa brute-force 429 giống AuthController
 */
@RestController
@RequestMapping({"/api/dangnhap", "/api/dang-nhap"})
public class DangNhapController {

    @Autowired
    private DangNhapService dangNhapService;

    public DangNhapController() {}

    public DangNhapController(DangNhapService dangNhapService) {
        this.dangNhapService = dangNhapService;
    }

    /**
     * Bước 4 trên Sequence Diagram 1: kiemTraDangNhap(email, matKhau)
     */
    @PostMapping("/kiemTraDangNhap")
    public ResponseEntity<?> kiemTraDangNhap(@RequestBody(required = false) Map<String, String> request) {
        String email = request != null ? request.get("email") : null;
        String matKhau = request == null ? null
                : (request.get("matKhau") != null ? request.get("matKhau") : request.get("password"));

        Map<String, Object> result = dangNhapService.kiemTraDangNhap(email, matKhau);
        boolean success = Boolean.TRUE.equals(result.get("success"));

        if (success) {
            HttpServletRequest currentReq = AuthSessionHelper.currentHttpRequestOrNull();
            AuthSessionHelper.bindAuthenticatedSession(currentReq, result, email);
            return ResponseEntity.ok(result);
        }
        if (Boolean.TRUE.equals(result.get("locked"))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(result);
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(result);
    }

    /**
     * Đăng ký tài khoản
     */
    @PostMapping("/dangKy")
    public ResponseEntity<?> dangKy(@RequestBody(required = false) Map<String, String> request) {
        String email = request != null ? request.get("email") : null;
        String matKhau = request == null ? null
                : (request.get("password") != null ? request.get("password") : request.get("matKhau"));
        String fullName = request == null ? null
                : (request.get("fullName") != null ? request.get("fullName") : request.get("full_name"));

        Map<String, Object> result = dangNhapService.dangKy(email, matKhau, fullName);
        boolean success = Boolean.TRUE.equals(result.get("success"));

        if (success) {
            return ResponseEntity.ok(result);
        }
        return ResponseEntity.badRequest().body(result);
    }
}
