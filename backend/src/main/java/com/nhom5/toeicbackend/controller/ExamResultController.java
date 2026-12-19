package com.nhom5.toeicbackend.controller;

import com.nhom5.toeicbackend.dao.ExamDAO;
import com.nhom5.toeicbackend.dao.ExamResultDAO;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.dto.HistorySummaryDto;
import com.nhom5.toeicbackend.dto.ReviewQuestionDto;
import com.nhom5.toeicbackend.dto.ReviewStimulusDto;
import com.nhom5.toeicbackend.model.Exam;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nhom5.toeicbackend.model.ExamResult;
import com.nhom5.toeicbackend.model.User;
import com.nhom5.toeicbackend.service.NopBaiServiceImpl;
import com.nhom5.toeicbackend.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * API Lịch sử làm bài (bảng exam_results & user_exam_details).
 *
 *  GET  /api/history?userId={id}&examType=&skill=  -> danh sách lịch sử của 1 học viên
 *  GET  /api/history/{id}                          -> chi tiết 1 lần làm bài + câu trả lời/lời giải
 *  GET  /api/history/{id}/details                  -> payload đầy đủ mở lại màn hình Review
 *
 * Lưu ý bảo mật (WP-B): Đã gỡ bỏ endpoint POST /api/history để ngăn client tự ghi
 * score/totalCorrect/totalQuestions vào Database. Mọi kết quả chỉ được tạo qua POST /api/exam/submit.
 */
@RestController
@RequestMapping("/api/history")
public class ExamResultController {

    @Autowired
    private ExamResultDAO examResultDAO;

    @Autowired
    private ExamDAO examDAO;

    @Autowired
    private UserDAO userDAO;

    @Autowired(required = false)
    private NopBaiServiceImpl nopBaiServiceImpl;

    @Autowired(required = false)
    private SessionAuthService sessionAuthService;

    @GetMapping
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Danh sách lịch sử làm bài của học viên hiện tại",
            content = @io.swagger.v3.oas.annotations.media.Content(
                    schema = @Schema(implementation = HistoryListSchema.class)
            )
    )
    public ResponseEntity<?> layLichSu(
            @RequestParam(value = "userId", required = false) Integer requestedUserId,
            @RequestParam(value = "examType", required = false) String examType,
            @RequestParam(value = "skill", required = false) String skill,
            HttpServletRequest request) {
        Integer authenticatedUserId = resolveActiveUserId(request);
        if (authenticatedUserId == null) {
            return loi(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập hoặc phiên đã hết hạn để xem lịch sử làm bài.");
        }
        if (requestedUserId != null && !authenticatedUserId.equals(requestedUserId)) {
            return loi(HttpStatus.FORBIDDEN, "Bạn chỉ có thể xem lịch sử của tài khoản mình.");
        }
        int userId = authenticatedUserId;

        boolean hasFilter = (examType != null && !examType.isBlank() && !"ALL".equalsIgnoreCase(examType))
                || (skill != null && !skill.isBlank() && !"ALL".equalsIgnoreCase(skill));
        List<ExamResult> ketQua = hasFilter
                ? examResultDAO.findByUserIdFiltered(userId, examType, skill)
                : examResultDAO.findByUserId(userId);
        Map<Integer, String> tenDe = new HashMap<>();

        List<HistorySummaryDto> ds = new ArrayList<>();
        for (ExamResult r : ketQua) {
            String title = tenDe.computeIfAbsent(r.getExamId(),
                    id -> examDAO.findById(id).map(Exam::getTitle).orElse("Đề thi #" + id));
            ds.add(toSummaryDto(r, title));
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("userId", userId);
        body.put("total", ds.size());
        body.put("history", ds);
        return ResponseEntity.ok(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> layChiTiet(
            @PathVariable("id") int id,
            HttpServletRequest request) {
        return buildHistoryDetailResponse(id, resolveActiveUserId(request), false);
    }

    @GetMapping("/{id}/details")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Chi tiết bài làm đã SUBMITTED kèm ReviewQuestionDto & ReviewStimulusDto",
            content = @io.swagger.v3.oas.annotations.media.Content(
                    schema = @Schema(implementation = ReviewDetailSchema.class)
            )
    )
    public ResponseEntity<?> layChiTietDayDu(
            @PathVariable("id") int id,
            HttpServletRequest request) {
        return buildHistoryDetailResponse(id, resolveActiveUserId(request), true);
    }

    private Integer resolveActiveUserId(HttpServletRequest request) {
        if (sessionAuthService != null) {
            return sessionAuthService.resolveActiveSessionUserId(request);
        }
        if (request == null || request.getSession(false) == null) {
            return null;
        }
        Object val = request.getSession(false).getAttribute("userId");
        if (!(val instanceof Integer uid)) {
            return null;
        }
        Optional<User> opt = userDAO.findById(uid);
        if (opt.isEmpty() || !opt.get().getIsActive()) {
            return null;
        }
        return uid;
    }

    private ResponseEntity<?> buildHistoryDetailResponse(int id, Integer authenticatedUserId, boolean includeFullReview) {
        if (authenticatedUserId == null) {
            return loi(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập hoặc phiên đã hết hạn để xem lịch sử làm bài.");
        }
        Optional<ExamResult> opt = examResultDAO.findById(id);
        if (opt.isEmpty()) {
            return loi(HttpStatus.NOT_FOUND, "Không tìm thấy lịch sử làm bài có id = " + id);
        }
        ExamResult r = opt.get();
        if (!authenticatedUserId.equals(r.getUserId())) {
            return loi(HttpStatus.FORBIDDEN, "Bạn chỉ có thể xem lịch sử của tài khoản mình.");
        }
        if (r.getStatus() == null || !"SUBMITTED".equalsIgnoreCase(r.getStatus().trim())) {
            return loi(HttpStatus.FORBIDDEN, "Bài thi chưa được nộp hoàn tất nên chưa thể xem đáp án và lời giải.");
        }
        String title = examDAO.findById(r.getExamId()).map(Exam::getTitle).orElse("Đề thi #" + r.getExamId());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("examTitle", title);
        body.put("result", toSummaryDto(r, title));
        body.put("durationSeconds", r.getDurationSeconds());

        if (nopBaiServiceImpl != null) {
            Map<String, Object> reviewPayload = nopBaiServiceImpl.buildResponseFromExistingResult(r);
            if (includeFullReview) {
                body.putAll(reviewPayload);
                body.put("examTitle", title);
                body.put("result", toSummaryDto(r, title));
                body.put("durationSeconds", r.getDurationSeconds());
            } else {
                body.put("details", reviewPayload.get("details"));
                body.put("partBreakdown", reviewPayload.get("partBreakdown"));
            }
        } else {
            body.put("details", examResultDAO.findDetailsByResultId(r.getId()));
        }
        return ResponseEntity.ok(body);
    }

    private HistorySummaryDto toSummaryDto(ExamResult r, String examTitle) {
        return new HistorySummaryDto(
                r.getId(),
                r.getUserId(),
                r.getExamId(),
                examTitle,
                r.getScore(),
                r.getTotalCorrect(),
                r.getTotalQuestions(),
                r.getSubmittedAt(),
                r.getExamType(),
                r.getSectionMode(),
                r.getSkill(),
                r.getSelectedParts(),
                r.getDurationSeconds(),
                r.getListeningToeicScore(),
                r.getReadingToeicScore(),
                r.getStatus()
        );
    }

    private record HistoryListSchema(
            boolean success,
            int userId,
            int total,
            List<HistorySummaryDto> history
    ) {}

    private record ReviewDetailSchema(
            boolean success,
            int resultId,
            int examId,
            String examTitle,
            HistorySummaryDto result,
            double score,
            int scoreToeic,
            int totalCorrect,
            int totalQuestions,
            List<ReviewQuestionDto> reviewQuestions,
            List<ReviewStimulusDto> reviewStimuli
    ) {}

    private ResponseEntity<Map<String, Object>> loi(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
