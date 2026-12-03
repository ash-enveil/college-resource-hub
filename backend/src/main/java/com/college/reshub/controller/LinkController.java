package com.college.reshub.controller;

import com.college.reshub.common.ApiResult;
import com.college.reshub.dto.LinkForm;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.security.LoginUser;
import com.college.reshub.security.UserContext;
import com.college.reshub.service.LinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "外部学习链接", description = "只保存链接地址与标签，支持收藏与分享")
@RestController
@RequestMapping("/api/links")
@RequiredArgsConstructor
public class LinkController {

    private final LinkService linkService;

    @Operation(summary = "已通过审核的链接列表")
    @GetMapping
    public ApiResult<List<ExternalLink>> list(@RequestParam(required = false) String keyword) {
        return ApiResult.ok(linkService.listApproved(keyword));
    }

    @Operation(summary = "我提交的链接")
    @GetMapping("/mine")
    public ApiResult<List<ExternalLink>> mine() {
        return ApiResult.ok(linkService.mine(UserContext.require().id()));
    }

    @Operation(summary = "提交外部学习链接")
    @PostMapping
    public ApiResult<ExternalLink> create(@Valid @RequestBody LinkForm form) {
        LoginUser user = UserContext.require();
        return ApiResult.ok(linkService.create(form, user));
    }

    @Operation(summary = "收藏/取消收藏链接")
    @PostMapping("/{id}/favorite")
    public ApiResult<Map<String, Object>> favorite(@PathVariable Long id) {
        LoginUser user = UserContext.require();
        return ApiResult.ok(Map.of("favorite", linkService.toggleFavorite(id, user)));
    }

    @Operation(summary = "删除自己提交的链接")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        linkService.delete(id, UserContext.require());
        return ApiResult.ok();
    }
}
