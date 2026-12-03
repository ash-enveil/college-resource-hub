package com.college.reshub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 资源元数据修改入参；文件本身不在此接口替换。
 */
public record ResourceUpdateForm(
        @NotBlank(message = "资源标题不能为空") @Size(max = 200, message = "资源标题过长") String title,
        @Size(max = 1000, message = "资源说明过长") String description,
        String category,
        Long courseId,
        Long chapterId,
        Long competitionCategoryId,
        @Size(max = 32, message = "版本号过长") String version,
        @Size(max = 300, message = "标签过长") String tags,
        @Size(max = 500, message = "外部链接过长") String externalUrl) {
}
