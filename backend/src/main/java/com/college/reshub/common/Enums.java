package com.college.reshub.common;

import java.util.Arrays;

public final class Enums {

    private Enums() {
    }

    public enum Role {
        ADMIN, TEACHER, STUDENT
    }

    public enum ResourceType {
        TEACHING, COMPETITION
    }

    public enum Category {
        COURSEWARE,      // 课件
        LAB_GUIDE,       // 实验指导
        CODE_SAMPLE,     // 代码示例
        TRAINING_DOC,    // 实训文档
        EXAM_PAPER,      // 试卷/真题
        NOTICE,          // 竞赛通知
        PAST_PAPER,      // 历年真题
        PREP_HANDOUT,    // 备赛讲义
        AWARD_CASE       // 获奖案例
    }

    public enum AuditStatus {
        PENDING, APPROVED, REJECTED
    }

    public enum ShelfStatus {
        ON, OFF
    }

    public enum BehaviorType {
        VIEW, FAVORITE, DOWNLOAD
    }

    public enum AuditAction {
        APPROVE, REJECT
    }

    public static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return Arrays.stream(type.getEnumConstants())
                .filter(e -> e.name().equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElseThrow(() -> new BizException("非法取值: " + value));
    }
}
