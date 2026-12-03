package com.college.reshub.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 课程目录相关入参：与实体分离，避免客户端直接改写 createdBy、createdAt 等字段。
 */
public final class CatalogForms {

    private CatalogForms() {
    }

    public record SpecialtyForm(
            @NotBlank(message = "专业名称不能为空") @Size(max = 100, message = "专业名称过长") String name,
            @Size(max = 32, message = "专业代码过长") String code,
            @Size(max = 500, message = "专业简介过长") String description) {
    }

    public record CourseForm(
            @NotNull(message = "所属专业不能为空") Long specialtyId,
            @NotBlank(message = "课程名称不能为空") @Size(max = 150, message = "课程名称过长") String name,
            @Size(max = 32, message = "课程代码过长") String code,
            @Size(max = 500, message = "课程简介过长") String description,
            @DecimalMin(value = "0", message = "学分不能为负数") BigDecimal credit) {
    }

    public record ChapterForm(
            @NotNull(message = "章节必须归属某门课程") Long courseId,
            @NotBlank(message = "章节标题不能为空") @Size(max = 150, message = "章节标题过长") String title,
            Integer sortNo,
            @Size(max = 500, message = "章节说明过长") String description) {
    }

    public record OfferingForm(
            @NotNull(message = "开课数据必须包含课程") Long courseId,
            @NotBlank(message = "开课数据必须包含学期") @Size(max = 32, message = "学期过长") String semester,
            @Size(max = 64, message = "班级名称过长") String className,
            Long teacherId,
            String status) {
    }

    public record CompetitionForm(
            @NotBlank(message = "竞赛名称不能为空") @Size(max = 150, message = "竞赛名称过长") String name,
            @Size(max = 32, message = "竞赛级别过长") String level,
            Long courseDirectionId,
            @Size(max = 500, message = "竞赛简介过长") String description) {
    }
}
