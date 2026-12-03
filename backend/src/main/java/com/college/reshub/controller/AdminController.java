package com.college.reshub.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.college.reshub.common.ApiResult;
import com.college.reshub.dto.AuditForm;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.entity.Resource;
import com.college.reshub.security.RequireRole;
import com.college.reshub.security.UserContext;
import com.college.reshub.service.LinkService;
import com.college.reshub.service.ResourceQuery;
import com.college.reshub.service.ResourceService;
import com.college.reshub.service.SimilarityService;
import com.college.reshub.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Tag(name = "管理员后台", description = "资源审核、外链审核、查重与统计")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@RequireRole("ADMIN")
public class AdminController {

    private final ResourceService resourceService;
    private final SimilarityService similarityService;
    private final StatsService statsService;
    private final LinkService linkService;

    // ---------- 资源审核 ----------

    @Operation(summary = "管理员资源列表")
    @GetMapping("/resources")
    public ApiResult<Page<Resource>> resources(@RequestParam(required = false) String type,
                                               @RequestParam(required = false) String auditStatus,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "20") long size) {
        ResourceQuery query = new ResourceQuery(type, null, null, null, null, keyword,
                auditStatus, null, null, page, size);
        return ApiResult.ok(resourceService.search(query, false));
    }

    @Operation(summary = "审核资源")
    @PostMapping("/resources/{id}/audit")
    public ApiResult<Resource> audit(@PathVariable Long id, @Valid @RequestBody AuditForm form) {
        return ApiResult.ok(resourceService.audit(id, form.action(), form.remark(), UserContext.require()));
    }

    @Operation(summary = "资源上架/下架")
    @PostMapping("/resources/{id}/shelf")
    public ApiResult<Resource> shelf(@PathVariable Long id, @RequestParam boolean on) {
        return ApiResult.ok(resourceService.shelf(id, on));
    }

    @Operation(summary = "疑似重复资源")
    @GetMapping("/resources/{id}/similar")
    public ApiResult<List<SimilarityService.Hit>> similar(@PathVariable Long id,
                                                          @RequestParam(defaultValue = "5") int limit) {
        return ApiResult.ok(similarityService.similarTo(id, limit));
    }

    // ---------- 外链审核 ----------

    @Operation(summary = "外链分页列表")
    @GetMapping("/links")
    public ApiResult<Page<ExternalLink>> links(@RequestParam(required = false) String status,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "20") long size) {
        return ApiResult.ok(linkService.page(keyword, status, page, size));
    }

    @Operation(summary = "审核外链")
    @PostMapping("/links/{id}/audit")
    public ApiResult<ExternalLink> auditLink(@PathVariable Long id, @Valid @RequestBody AuditForm form) {
        boolean approve = "APPROVE".equalsIgnoreCase(form.action());
        return ApiResult.ok(linkService.audit(id, approve, form.remark()));
    }

    @Operation(summary = "删除外链")
    @DeleteMapping("/links/{id}")
    public ApiResult<Void> deleteLink(@PathVariable Long id) {
        linkService.delete(id, UserContext.require());
        return ApiResult.ok();
    }

    // ---------- 统计 ----------

    @Operation(summary = "统计概览")
    @GetMapping("/stats/overview")
    public ApiResult<Map<String, Object>> overview() {
        return ApiResult.ok(statsService.overview());
    }

    @Operation(summary = "近 N 天上传趋势")
    @GetMapping("/stats/trend")
    public ApiResult<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "30") int days) {
        return ApiResult.ok(statsService.dailyUploads(days));
    }

    @Operation(summary = "近 N 天行为趋势")
    @GetMapping("/stats/behavior")
    public ApiResult<List<Map<String, Object>>> behavior(@RequestParam(defaultValue = "30") int days) {
        return ApiResult.ok(statsService.behaviorTrend(days));
    }

    @Operation(summary = "按课程统计")
    @GetMapping("/stats/by-course")
    public ApiResult<List<Map<String, Object>>> byCourse(@RequestParam(defaultValue = "10") int limit) {
        return ApiResult.ok(statsService.byCourse(limit));
    }

    @Operation(summary = "按竞赛统计")
    @GetMapping("/stats/by-competition")
    public ApiResult<List<Map<String, Object>>> byCompetition(@RequestParam(defaultValue = "10") int limit) {
        return ApiResult.ok(statsService.byCompetition(limit));
    }

    @Operation(summary = "热门资源")
    @GetMapping("/stats/top")
    public ApiResult<List<Map<String, Object>>> top(@RequestParam(defaultValue = "10") int limit) {
        return ApiResult.ok(statsService.topResources(limit));
    }

    @Operation(summary = "低活跃资源")
    @GetMapping("/stats/low-activity")
    public ApiResult<List<Map<String, Object>>> lowActivity(@RequestParam(defaultValue = "20") int limit) {
        return ApiResult.ok(statsService.lowActivityResources(limit));
    }

    @Operation(summary = "导出低活跃资源 CSV")
    @GetMapping("/stats/low-activity/export")
    public ResponseEntity<byte[]> exportLowActivity(@RequestParam(defaultValue = "50") int limit) {
        byte[] body = statsService.lowActivityCsv(limit).getBytes(StandardCharsets.UTF_8);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("low-activity-resources.csv", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
