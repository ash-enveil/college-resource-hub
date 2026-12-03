package com.college.reshub.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.college.reshub.common.ApiResult;
import com.college.reshub.common.Enums;
import com.college.reshub.dto.ResourceUpdateForm;
import com.college.reshub.entity.Resource;
import com.college.reshub.security.LoginUser;
import com.college.reshub.security.RequireRole;
import com.college.reshub.security.UserContext;
import com.college.reshub.service.RecommendService;
import com.college.reshub.service.ResourceForm;
import com.college.reshub.service.ResourceQuery;
import com.college.reshub.service.ResourceService;
import com.college.reshub.service.SimilarityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "教学与竞赛资源", description = "上传、检索、详情、收藏、下载与推荐")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ResourceController {

    private final ResourceService resourceService;
    private final RecommendService recommendService;
    private final SimilarityService similarityService;

    // ---------- 检索浏览 ----------

    @Operation(summary = "资源多条件检索")
    @GetMapping("/resources")
    public ApiResult<Page<Resource>> list(@RequestParam(required = false) String type,
                                          @RequestParam(required = false) String category,
                                          @RequestParam(required = false) Long courseId,
                                          @RequestParam(required = false) Long chapterId,
                                          @RequestParam(required = false) Long competitionCategoryId,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(defaultValue = "1") long page,
                                          @RequestParam(defaultValue = "12") long size) {
        LoginUser user = UserContext.require();
        boolean admin = Enums.Role.ADMIN.name().equals(user.role());
        ResourceQuery query = new ResourceQuery(type, category, courseId, chapterId, competitionCategoryId,
                keyword, null, null, null, page, size);
        return ApiResult.ok(resourceService.search(query, !admin));
    }

    @Operation(summary = "资源详情")
    @GetMapping("/resources/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        LoginUser user = UserContext.require();
        Resource resource = resourceService.detailFor(resourceService.require(id), user);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resource", resource);
        data.put("favorite", resourceService.isFavorite(id, user.id()));
        return ApiResult.ok(data);
    }

    @Operation(summary = "记录浏览")
    @PostMapping("/resources/{id}/view")
    public ApiResult<Resource> view(@PathVariable Long id) {
        LoginUser user = UserContext.require();
        return ApiResult.ok(resourceService.view(id, user));
    }

    @Operation(summary = "收藏/取消收藏资源")
    @PostMapping("/resources/{id}/favorite")
    public ApiResult<Map<String, Object>> favorite(@PathVariable Long id) {
        LoginUser user = UserContext.require();
        boolean favored = resourceService.toggleFavorite(id, user);
        return ApiResult.ok(Map.of("favorite", favored));
    }

    @Operation(summary = "下载资源文件")
    @GetMapping("/resources/{id}/download")
    public ResponseEntity<org.springframework.core.io.Resource> download(@PathVariable Long id) {
        LoginUser user = UserContext.require();
        Resource resource = resourceService.prepareDownload(id, user);
        Path file = resourceService.resolveFile(resource);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(resource.getFileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(file));
    }

    // ---------- 教师上传与维护 ----------

    @Operation(summary = "上传单个资源")
    @PostMapping("/resources")
    @RequireRole({"TEACHER", "ADMIN"})
    public ApiResult<Map<String, Object>> upload(@RequestParam(value = "file", required = false) MultipartFile file,
                                                 @RequestParam String type,
                                                 @RequestParam String category,
                                                 @RequestParam String title,
                                                 @RequestParam(required = false) String description,
                                                 @RequestParam(required = false) Long courseId,
                                                 @RequestParam(required = false) Long chapterId,
                                                 @RequestParam(required = false) Long competitionCategoryId,
                                                 @RequestParam(required = false) String version,
                                                 @RequestParam(required = false) String tags,
                                                 @RequestParam(required = false) String externalUrl) {
        LoginUser user = UserContext.require();
        ResourceForm form = new ResourceForm(type, category, title, description,
                courseId, chapterId, competitionCategoryId, version, tags, externalUrl);
        Resource resource = resourceService.create(file, form, user);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resource", resource);
        return ApiResult.ok(data);
    }

    @Operation(summary = "批量上传资源")
    @PostMapping("/resources/batch")
    @RequireRole({"TEACHER", "ADMIN"})
    public ApiResult<List<Resource>> batchUpload(@RequestParam("files") List<MultipartFile> files,
                                                 @RequestParam String type,
                                                 @RequestParam String category,
                                                 @RequestParam(required = false) String title,
                                                 @RequestParam(required = false) String description,
                                                 @RequestParam(required = false) Long courseId,
                                                 @RequestParam(required = false) Long chapterId,
                                                 @RequestParam(required = false) Long competitionCategoryId,
                                                 @RequestParam(required = false) String version,
                                                 @RequestParam(required = false) String tags) {
        LoginUser user = UserContext.require();
        ResourceForm form = new ResourceForm(type, category, title, description,
                courseId, chapterId, competitionCategoryId, version, tags, null);
        return ApiResult.ok(resourceService.batchCreate(files, form, user));
    }

    @Operation(summary = "修改资源元数据")
    @PutMapping("/resources/{id}")
    @RequireRole({"TEACHER", "ADMIN"})
    public ApiResult<Resource> update(@PathVariable Long id, @Valid @RequestBody ResourceUpdateForm form) {
        return ApiResult.ok(resourceService.update(id, form, UserContext.require()));
    }

    @Operation(summary = "删除资源")
    @DeleteMapping("/resources/{id}")
    @RequireRole({"TEACHER", "ADMIN"})
    public ApiResult<Void> delete(@PathVariable Long id) {
        resourceService.delete(id, UserContext.require());
        return ApiResult.ok();
    }

    @Operation(summary = "上传前查重提示")
    @GetMapping("/resources/similar-hint")
    @RequireRole({"TEACHER", "ADMIN"})
    public ApiResult<List<SimilarityService.Hit>> similarHint(@RequestParam String title,
                                                              @RequestParam(required = false) String tags,
                                                              @RequestParam(required = false) String type,
                                                              @RequestParam(required = false) Long excludeId,
                                                              @RequestParam(defaultValue = "5") int limit) {
        return ApiResult.ok(similarityService.hint(title, tags, type, excludeId, limit));
    }

    // ---------- 推荐 ----------

    @Operation(summary = "AI 个性化推荐（失败自动降级热门）")
    @GetMapping("/recommend")
    public ApiResult<RecommendService.RecommendResult> recommend(@RequestParam(required = false) Integer topN) {
        return ApiResult.ok(recommendService.recommend(UserContext.require(), topN));
    }
}
