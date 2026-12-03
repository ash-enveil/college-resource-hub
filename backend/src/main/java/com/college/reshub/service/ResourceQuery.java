package com.college.reshub.service;

public record ResourceQuery(
        String type,
        String category,
        Long courseId,
        Long chapterId,
        Long competitionCategoryId,
        String keyword,
        String auditStatus,
        String shelfStatus,
        Long uploaderId,
        long page,
        long size
) {
}
