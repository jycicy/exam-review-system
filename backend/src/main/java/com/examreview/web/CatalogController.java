package com.examreview.web;

import com.examreview.api.ApiViews.AiStatus;
import com.examreview.api.ApiViews.KnowledgeStat;
import com.examreview.api.ApiViews.KnowledgeView;
import com.examreview.api.ApiViews.NoticeView;
import com.examreview.api.ApiViews.Overview;
import com.examreview.api.ApiViews.PageResult;
import com.examreview.api.ApiViews.SceneView;
import com.examreview.api.ApiViews.TrendPoint;
import com.examreview.api.ApiViews.UserView;
import com.examreview.common.ApiResponse;
import com.examreview.service.CatalogService;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class CatalogController {
    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    public record ScenePreference(@NotNull String sceneId, String timezone) {}

    @GetMapping("/api/system/health")
    public ApiResponse<Map<String, String>> health() {
        return ApiResponse.ok(Map.of("status", "up"));
    }

    @GetMapping("/api/system/status")
    public ApiResponse<AiStatus> status() {
        return ApiResponse.ok(catalogService.aiStatus());
    }

    @GetMapping("/api/scenes")
    public ApiResponse<List<SceneView>> scenes() {
        return ApiResponse.ok(catalogService.scenes());
    }

    @GetMapping("/api/knowledge-points")
    public ApiResponse<List<KnowledgeView>> knowledge(@RequestParam long sceneId) {
        return ApiResponse.ok(catalogService.knowledge(sceneId));
    }

    @PutMapping("/api/me/scene")
    public ApiResponse<UserView> scene(@RequestBody ScenePreference request) {
        return ApiResponse.ok(catalogService.meScene(com.examreview.support.Support.id(request.sceneId()), request.timezone()));
    }

    @GetMapping("/api/notifications")
    public ApiResponse<PageResult<NoticeView>> notifications(@RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(catalogService.notifications(page, size));
    }

    @PostMapping("/api/notifications/{id}/read")
    public ApiResponse<Void> read(@PathVariable String id) {
        catalogService.read(com.examreview.support.Support.id(id));
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/notifications/read-all")
    public ApiResponse<Void> readAll() {
        catalogService.readAll();
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/stats/overview")
    public ApiResponse<Overview> overview() {
        return ApiResponse.ok(catalogService.overview());
    }

    @GetMapping("/api/stats/trend")
    public ApiResponse<List<TrendPoint>> trend(@RequestParam(defaultValue = "14") int days) {
        return ApiResponse.ok(catalogService.trend(days));
    }

    @GetMapping("/api/stats/knowledge")
    public ApiResponse<List<KnowledgeStat>> knowledgeStats() {
        return ApiResponse.ok(catalogService.knowledgeStats());
    }
}
