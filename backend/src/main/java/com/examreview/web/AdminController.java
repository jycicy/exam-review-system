package com.examreview.web;

import com.examreview.api.ApiViews.AuditView;
import com.examreview.api.ApiViews.BankView;
import com.examreview.api.ApiViews.DocumentView;
import com.examreview.api.ApiViews.KnowledgeView;
import com.examreview.api.ApiViews.PageResult;
import com.examreview.api.ApiViews.SceneView;
import com.examreview.api.ApiViews.TaskView;
import com.examreview.api.ApiViews.UserView;
import com.examreview.common.ApiResponse;
import com.examreview.reviewalg.OptionChecks;
import com.examreview.service.AdminService;
import com.examreview.support.Support;
import org.springframework.http.MediaType;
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
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    public record SceneRequest(String id, Integer version, String code, String name, String description, boolean enabled, int sortOrder) {}
    public record KnowledgeRequest(String id, Integer version, String sceneId, String parentId, String name, String code, String description, boolean enabled) {}
    public record BankRequest(String id, Integer version, String sceneId, String questionType, String stem, List<OptionChecks.OptionItem> options,
                              String standardAnswer, String analysis, boolean enabled, List<String> knowledgePointIds) {}
    public record NoticeRequest(String userId, String title, String body) {}

    @GetMapping("/scenes")
    public ApiResponse<List<SceneView>> scenes() {
        return ApiResponse.ok(adminService.scenes());
    }

    @PostMapping("/scenes")
    public ApiResponse<SceneView> createScene(@RequestBody SceneRequest request) {
        return ApiResponse.ok(adminService.saveScene(null, null, request.code(), request.name(), request.description(), request.enabled(), request.sortOrder()));
    }

    @PutMapping("/scenes/{id}")
    public ApiResponse<SceneView> updateScene(@PathVariable String id, @RequestBody SceneRequest request) {
        return ApiResponse.ok(adminService.saveScene(Support.id(id), request.version(), request.code(), request.name(), request.description(), request.enabled(), request.sortOrder()));
    }

    @GetMapping("/knowledge-points")
    public ApiResponse<List<KnowledgeView>> knowledge(@RequestParam(required = false) Long sceneId) {
        return ApiResponse.ok(adminService.knowledge(sceneId));
    }

    @PostMapping("/knowledge-points")
    public ApiResponse<KnowledgeView> createKnowledge(@RequestBody KnowledgeRequest request) {
        return ApiResponse.ok(adminService.saveKnowledge(null, null, Support.id(request.sceneId()), request.parentId() == null ? null : Support.id(request.parentId()), request.name(), request.code(), request.description(), request.enabled()));
    }

    @PutMapping("/knowledge-points/{id}")
    public ApiResponse<KnowledgeView> updateKnowledge(@PathVariable String id, @RequestBody KnowledgeRequest request) {
        return ApiResponse.ok(adminService.saveKnowledge(Support.id(id), request.version(), Support.id(request.sceneId()), request.parentId() == null || request.parentId().isBlank() ? null : Support.id(request.parentId()), request.name(), request.code(), request.description(), request.enabled()));
    }

    @GetMapping("/bank-questions")
    public ApiResponse<List<BankView>> bank(@RequestParam(required = false) Long sceneId) {
        return ApiResponse.ok(adminService.bank(sceneId));
    }

    @PostMapping("/bank-questions")
    public ApiResponse<BankView> createBank(@RequestBody BankRequest request) {
        return ApiResponse.ok(adminService.saveBank(null, null, Support.id(request.sceneId()), request.questionType(), request.stem(), request.options(),
                request.standardAnswer(), request.analysis(), request.enabled(), ids(request.knowledgePointIds())));
    }

    @PutMapping("/bank-questions/{id}")
    public ApiResponse<BankView> updateBank(@PathVariable String id, @RequestBody BankRequest request) {
        return ApiResponse.ok(adminService.saveBank(Support.id(id), request.version(), Support.id(request.sceneId()), request.questionType(), request.stem(),
                request.options(), request.standardAnswer(), request.analysis(), request.enabled(), ids(request.knowledgePointIds())));
    }

    private static List<Long> ids(List<String> raw) {
        return raw == null ? List.of() : raw.stream().map(Support::id).toList();
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocumentView> upload(@RequestParam String sceneId, @RequestParam String title, @RequestPart("file") MultipartFile file) throws Exception {
        return ApiResponse.ok(adminService.uploadDocument(Support.id(sceneId), title, file.getOriginalFilename(), file.getBytes()));
    }

    @GetMapping("/documents")
    public ApiResponse<List<DocumentView>> documents() {
        return ApiResponse.ok(adminService.documents());
    }

    @PostMapping("/documents/{id}/reindex")
    public ApiResponse<DocumentView> reindex(@PathVariable String id) {
        return ApiResponse.ok(adminService.reindex(Support.id(id)));
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/documents/{id}")
    public ApiResponse<DocumentView> delete(@PathVariable String id) {
        return ApiResponse.ok(adminService.deleteDocument(Support.id(id)));
    }

    @GetMapping("/index-tasks")
    public ApiResponse<List<TaskView>> tasks() {
        return ApiResponse.ok(adminService.indexTasks());
    }

    @GetMapping("/audit")
    public ApiResponse<PageResult<AuditView>> audit(@RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.audit(page, size));
    }

    @PostMapping("/notifications")
    public ApiResponse<Map<String, Integer>> notify(@RequestBody NoticeRequest request) {
        int count = adminService.broadcast(request.userId() == null || request.userId().isBlank() ? null : Support.id(request.userId()), request.title(), request.body());
        return ApiResponse.ok(Map.of("count", count));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserView>> users() {
        return ApiResponse.ok(adminService.users());
    }
}
