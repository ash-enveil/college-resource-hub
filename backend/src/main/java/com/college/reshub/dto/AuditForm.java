package com.college.reshub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuditForm(
        @NotBlank(message = "审核动作不能为空") String action,
        @Size(max = 500, message = "审核备注过长") String remark) {
}
