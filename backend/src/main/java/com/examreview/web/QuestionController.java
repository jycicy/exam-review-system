package com.examreview.web;

import com.examreview.api.ApiViews.ExplanationView;
import com.examreview.api.ApiViews.PageResult;
import com.examreview.api.ApiViews.QuestionListItem;
import com.examreview.api.ApiViews.QuestionView;
import com.examreview.api.ApiViews.SimilarView;
import com.examreview.api.ApiViews.TaskView;
import com.examreview.common.ApiResponse;
import com.examreview.reviewalg.OptionChecks;
import com.examreview.service.QuestionService;
import com.examreview.support.Support;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {
    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    public record ManualRequest(@NotBlank String sceneId, @NotBlank String questionType, @NotBlank String stem,
                                List<OptionChecks.OptionItem> options, String standardAnswer, String userAnalysis, Boolean demoMark) {}
    public record UpdateRequest(@NotNull Integer version, @NotBlank String sceneId, @NotBlank String questionType, @NotBlank String stem,
                                List<OptionChecks.OptionItem> options, String standardAnswer, String userAnalysis) {}
    public record VersionRequest(@NotNull Integer version) {}
    public record TagRequest(@NotNull Integer version, List<String> knowledgePointIds) {}

    @PostMapping
    public ApiResponse<QuestionView> create(@RequestBody ManualRequest request) {
        return ApiResponse.ok(questionService.createManual(Support.id(request.sceneId()), request.questionType(), request.stem(), request.options(),
                request.standardAnswer(), request.userAnalysis(), Boolean.TRUE.equals(request.demoMark())));
    }

    @PostMapping(value = "/screenshot", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<QuestionView> screenshot(@RequestParam String sceneId, @RequestPart("file") MultipartFile file) throws Exception {
        return ApiResponse.ok(questionService.createScreenshot(Support.id(sceneId), file.getOriginalFilename(), file.getBytes()));
    }

    @GetMapping
    public ApiResponse<PageResult<QuestionListItem>> list(@RequestParam(required = false) String status, @RequestParam(required = false) Long sceneId,
                                                          @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(questionService.page(status, sceneId, keyword, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<QuestionView> detail(@PathVariable String id) {
        return ApiResponse.ok(questionService.detail(Support.id(id)));
    }

    @PutMapping("/{id}")
    public ApiResponse<QuestionView> update(@PathVariable String id, @RequestBody UpdateRequest request) {
        return ApiResponse.ok(questionService.update(Support.id(id), request.version(), Support.id(request.sceneId()), request.questionType(),
                request.stem(), request.options(), request.standardAnswer(), request.userAnalysis()));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<QuestionView> confirm(@PathVariable String id, @RequestBody VersionRequest request) {
        return ApiResponse.ok(questionService.confirm(Support.id(id), request.version()));
    }

    @PutMapping("/{id}/knowledge")
    public ApiResponse<QuestionView> tag(@PathVariable String id, @RequestBody TagRequest request) {
        return ApiResponse.ok(questionService.tag(Support.id(id), request.version(),
                request.knowledgePointIds() == null ? List.of() : request.knowledgePointIds().stream().map(Support::id).toList()));
    }

    @PostMapping("/{id}/explain")
    public ApiResponse<ExplanationView> explain(@PathVariable String id) {
        return ApiResponse.ok(questionService.explain(Support.id(id)));
    }

    @GetMapping("/{id}/similar")
    public ApiResponse<List<SimilarView>> similar(@PathVariable String id) {
        return ApiResponse.ok(questionService.similar(Support.id(id)));
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<QuestionView> archive(@PathVariable String id, @RequestBody VersionRequest request) {
        return ApiResponse.ok(questionService.archive(Support.id(id), request.version()));
    }

    @PostMapping("/{id}/restore")
    public ApiResponse<QuestionView> restore(@PathVariable String id, @RequestBody VersionRequest request) {
        return ApiResponse.ok(questionService.restore(Support.id(id), request.version()));
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<byte[]> attachment(@PathVariable String id) {
        QuestionService.AttachmentPayload payload = questionService.attachment(Support.id(id));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_TYPE, payload.mime()).body(payload.bytes());
    }

    @GetMapping("/{id}/tasks")
    public ApiResponse<List<TaskView>> tasks(@PathVariable String id) {
        return ApiResponse.ok(questionService.tasks(Support.id(id)));
    }
}
