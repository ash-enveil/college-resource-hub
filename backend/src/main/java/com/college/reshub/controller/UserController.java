package com.college.reshub.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.college.reshub.common.ApiResult;
import com.college.reshub.dto.UserForms;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.entity.Resource;
import com.college.reshub.entity.SysUser;
import com.college.reshub.security.LoginUser;
import com.college.reshub.security.RequireRole;
import com.college.reshub.security.UserContext;
import com.college.reshub.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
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

@Tag(name = "用户与个人中心", description = "管理员账号管理、个人资料、收藏与浏览历史")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // ---------- 管理员：账号管理 ----------

    @Operation(summary = "用户分页列表")
    @GetMapping("/admin/users")
    @RequireRole("ADMIN")
    public ApiResult<Page<SysUser>> page(@RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String role,
                                         @RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "20") long size) {
        return ApiResult.ok(userService.page(keyword, role, page, size));
    }

    @Operation(summary = "新增用户")
    @PostMapping("/admin/users")
    @RequireRole("ADMIN")
    public ApiResult<SysUser> create(@Valid @RequestBody UserForms.CreateForm form) {
        return ApiResult.ok(userService.create(form));
    }

    @Operation(summary = "编辑用户")
    @PutMapping("/admin/users/{id}")
    @RequireRole("ADMIN")
    public ApiResult<SysUser> update(@PathVariable Long id, @Valid @RequestBody UserForms.UpdateForm form) {
        return ApiResult.ok(userService.update(id, form, UserContext.require()));
    }

    @Operation(summary = "重置用户密码")
    @PostMapping("/admin/users/{id}/reset-password")
    @RequireRole("ADMIN")
    public ApiResult<Void> resetPassword(@PathVariable Long id,
                                         @Valid @RequestBody UserForms.ResetPasswordForm form) {
        userService.resetPassword(id, form.newPassword());
        return ApiResult.ok();
    }

    @Operation(summary = "删除用户")
    @DeleteMapping("/admin/users/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Void> delete(@PathVariable Long id) {
        userService.delete(id, UserContext.require());
        return ApiResult.ok();
    }

    // ---------- 个人中心 ----------

    @Operation(summary = "个人中心概览")
    @GetMapping("/me")
    public ApiResult<Map<String, Object>> me() {
        return ApiResult.ok(userService.summary(UserContext.require()));
    }

    @Operation(summary = "修改个人资料")
    @PutMapping("/me")
    public ApiResult<Void> updateProfile(@Valid @RequestBody UserForms.ProfileForm form) {
        userService.updateProfile(UserContext.require().id(), form.realName());
        return ApiResult.ok();
    }

    @Operation(summary = "修改密码")
    @PutMapping("/me/password")
    public ApiResult<Void> changePassword(@Valid @RequestBody UserForms.PasswordForm form) {
        userService.changePassword(UserContext.require().id(), form.oldPassword(), form.newPassword());
        return ApiResult.ok();
    }

    @Operation(summary = "我的资源收藏")
    @GetMapping("/me/favorites/resources")
    public ApiResult<List<Map<String, Object>>> favoriteResources() {
        return ApiResult.ok(userService.favoriteResources(UserContext.require().id()));
    }

    @Operation(summary = "我的链接收藏")
    @GetMapping("/me/favorites/links")
    public ApiResult<List<Map<String, Object>>> favoriteLinks() {
        return ApiResult.ok(userService.favoriteLinks(UserContext.require().id()));
    }

    @Operation(summary = "我上传的资源")
    @GetMapping("/me/uploads")
    public ApiResult<List<Resource>> uploads() {
        return ApiResult.ok(userService.uploads(UserContext.require().id()));
    }

    @Operation(summary = "我的浏览下载历史")
    @GetMapping("/me/history")
    public ApiResult<List<Map<String, Object>>> history(@RequestParam(defaultValue = "30") int limit) {
        return ApiResult.ok(userService.history(UserContext.require().id(), limit));
    }
}
