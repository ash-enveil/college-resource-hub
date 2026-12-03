package com.college.reshub.service;

/**
 * 资源上传时由前端提交的元数据，文件本身单独通过 multipart 传入。
 */
public record ResourceForm(
        String type,
        String category,
        String title,
        String description,
        Long courseId,
        Long chapterId,
        Long competitionCategoryId,
        String version,
        String tags,
        String externalUrl
) {
}
