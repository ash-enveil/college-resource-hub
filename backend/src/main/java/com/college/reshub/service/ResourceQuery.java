package com.college.reshub.service;

/**
 * 资源检索条件。
 * 普通用户检索与管理员列表所需的字段不同，通过静态工厂构造，避免调用处出现一长串 null。
 */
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

    /** 前台检索：只看已通过、已上架的资源 */
    public static ResourceQuery forMember(String type, String category, Long courseId, Long chapterId,
                                          Long competitionCategoryId, String keyword, long page, long size) {
        return new ResourceQuery(type, category, courseId, chapterId, competitionCategoryId, keyword,
                null, null, null, page, size);
    }

    /** 管理端列表：不限制审核/上架状态，由 auditStatus 条件过滤 */
    public static ResourceQuery forAdmin(String type, String auditStatus, String keyword, long page, long size) {
        return new ResourceQuery(type, null, null, null, null, keyword, auditStatus, null, null, page, size);
    }
}
