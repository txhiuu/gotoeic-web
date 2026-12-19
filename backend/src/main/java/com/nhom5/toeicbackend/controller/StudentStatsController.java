package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dto.ApiMessageDto;
import com.nhom5.toeicbackend.dto.LeaderboardResponseDto;
import com.nhom5.toeicbackend.dto.StudentStatsDto;
import com.nhom5.toeicbackend.service.SessionAuthService;
import com.nhom5.toeicbackend.service.StudentStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller cung cấp thống kê cá nhân học viên (GET /api/stats/me)
 * và bảng xếp hạng công khai công bằng (GET /api/leaderboard).
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Student Statistics & Leaderboard", description = "Thống kê tiến độ học tập cá nhân và bảng xếp hạng TOEIC L&R")
public class StudentStatsController {

    private final StudentStatsService studentStatsService;
    private final SessionAuthService sessionAuthService;

    public StudentStatsController(
            StudentStatsService studentStatsService,
            SessionAuthService sessionAuthService) {
        this.studentStatsService = studentStatsService;
        this.sessionAuthService = sessionAuthService;
    }

    @GetMapping("/stats/me")
    @Operation(
            summary = "Lấy thống kê tiến độ học tập cá nhân của người dùng đang đăng nhập",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Thống kê tổng quan, kỹ năng, Part và xu hướng",
                            content = @Content(schema = @Schema(implementation = StudentStatsDto.class))),
                    @ApiResponse(responseCode = "400", description = "Tham số period không hợp lệ",
                            content = @Content(schema = @Schema(implementation = ApiMessageDto.class))),
                    @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc phiên không hợp lệ",
                            content = @Content(schema = @Schema(implementation = ApiMessageDto.class))),
                    @ApiResponse(responseCode = "403", description = "Từ chối truy cập thống kê của tài khoản khác",
                            content = @Content(schema = @Schema(implementation = ApiMessageDto.class)))
            }
    )
    public ResponseEntity<?> getMyStats(
            @RequestParam(value = "period", required = false, defaultValue = "all") String period,
            @RequestParam(value = "userId", required = false) Integer requestedUserId,
            HttpServletRequest request) {

        Integer authenticatedUserId = sessionAuthService.resolveActiveSessionUserId(request);
        if (authenticatedUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiMessageDto("Vui lòng đăng nhập để xem thống kê học tập cá nhân."));
        }
        if (requestedUserId != null && !authenticatedUserId.equals(requestedUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiMessageDto("Không thể truy cập thống kê của tài khoản khác."));
        }

        try {
            StudentStatsDto stats = studentStatsService.getStudentStats(authenticatedUserId, period);
            return ResponseEntity.ok(stats);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiMessageDto(ex.getMessage()));
        }
    }

    @GetMapping("/leaderboard")
    @Operation(
            summary = "Lấy bảng xếp hạng điểm TOEIC L&R Mock Test của học viên đang hoạt động",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Danh sách xếp hạng Top N",
                            content = @Content(schema = @Schema(implementation = LeaderboardResponseDto.class))),
                    @ApiResponse(responseCode = "400", description = "Tham số limit không hợp lệ",
                            content = @Content(schema = @Schema(implementation = ApiMessageDto.class)))
            }
    )
    public ResponseEntity<?> getLeaderboard(
            @RequestParam(value = "limit", required = false, defaultValue = "10") Integer limit,
            HttpServletRequest request) {
        Integer activeViewerUserId = sessionAuthService.resolveActiveSessionUserId(request);
        try {
            LeaderboardResponseDto leaderboard = studentStatsService.getLeaderboard(limit, activeViewerUserId);
            return ResponseEntity.ok(leaderboard);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiMessageDto(ex.getMessage()));
        }
    }
}
