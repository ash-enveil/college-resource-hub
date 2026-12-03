package com.college.reshub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 用户与个人中心入参。
 */
public final class UserForms {

    private UserForms() {
    }

    public record CreateForm(
            @NotBlank(message = "用户名不能为空")
            @Pattern(regexp = "^[a-zA-Z0-9_]{3,32}$", message = "用户名需为 3-32 位字母、数字或下划线") String username,
            @NotBlank(message = "密码不能为空") @Size(min = 6, max = 64, message = "密码长度需为 6-64 位") String password,
            @NotBlank(message = "姓名不能为空") @Size(max = 64, message = "姓名过长") String realName,
            @NotBlank(message = "角色不能为空") String role,
            Long specialtyId,
            String status) {
    }

    public record UpdateForm(
            @NotBlank(message = "姓名不能为空") @Size(max = 64, message = "姓名过长") String realName,
            @NotBlank(message = "角色不能为空") String role,
            Long specialtyId,
            String status) {
    }

    public record PasswordForm(
            @NotBlank(message = "原密码不能为空") String oldPassword,
            @NotBlank(message = "新密码不能为空") @Size(min = 6, max = 64, message = "新密码长度需为 6-64 位") String newPassword) {
    }

    public record ResetPasswordForm(
            @NotBlank(message = "新密码不能为空") @Size(min = 6, max = 64, message = "新密码长度需为 6-64 位") String newPassword) {
    }

    public record ProfileForm(
            @NotBlank(message = "姓名不能为空") @Size(max = 64, message = "姓名过长") String realName) {
    }
}
