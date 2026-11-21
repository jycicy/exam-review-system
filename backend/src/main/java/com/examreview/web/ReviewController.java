package com.examreview.web;

import com.examreview.api.ApiViews.AttemptView;
import com.examreview.api.ApiViews.ScheduleView;
import com.examreview.api.ApiViews.TodayItem;
import com.examreview.common.ApiResponse;
import com.examreview.service.ReviewService;
import com.examreview.support.Support;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/review")
public class ReviewController {
    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    public record PlanRequest(List<String> questionIds) {}
    public record SubmitRequest(@NotBlank String scheduleId, @NotNull Integer version, @NotBlank String idempotencyKey,
                                @NotBlank String mode, String answer, String selfRating, String sessionId, Boolean hintUsed) {}

    @PostMapping("/plans")
    public ApiResponse<List<ScheduleView>> plans(@RequestBody(required = false) PlanRequest request) {
        List<Long> ids = request == null || request.questionIds() == null ? List.of() : request.questionIds().stream().map(Support::id).toList();
        return ApiResponse.ok(reviewService.generate(ids));
    }

    @GetMapping("/today")
    public ApiResponse<List<TodayItem>> today() {
        return ApiResponse.ok(reviewService.today());
    }

    @GetMapping("/plan")
    public ApiResponse<List<ScheduleView>> plan(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(reviewService.plan(from, to));
    }

    @PostMapping("/submit")
    public ApiResponse<AttemptView> submit(@RequestBody SubmitRequest request) {
        return ApiResponse.ok(reviewService.submit(request.sessionId() == null || request.sessionId().isBlank() ? null : Support.id(request.sessionId()),
                Support.id(request.scheduleId()), request.version(), request.idempotencyKey(),
                request.mode(), request.answer(), request.selfRating(), Boolean.TRUE.equals(request.hintUsed())));
    }
}
