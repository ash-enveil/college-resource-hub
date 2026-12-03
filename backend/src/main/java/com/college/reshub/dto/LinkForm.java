package com.college.reshub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 外部学习链接入参：系统只保存标题、标签与 URL，不抓取第三方内容。
 */
public record LinkForm(
        @NotBlank(message = "链接标题不能为空") @Size(max = 200, message = "链接标题过长") String title,
        @NotBlank(message = "链接地址不能为空") @Size(max = 500, message = "链接地址过长") String url,
        @Size(max = 300, message = "标签过长") String tags,
        @Size(max = 500, message = "链接说明过长") String description) {
}
