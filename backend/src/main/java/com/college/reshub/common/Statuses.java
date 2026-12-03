package com.college.reshub.common;

/**
 * 业务状态字面量集中定义。
 * 数据库与接口里存的是字符串，集中定义可避免各处手写拼错，也便于检索“哪些地方用到了某状态”。
 * 取值与 {@link Enums} 中的枚举名保持一致。
 */
public final class Statuses {

    /** 审核、外链状态：待审核 */
    public static final String PENDING = "PENDING";
    /** 审核、外链状态：已通过 */
    public static final String APPROVED = "APPROVED";
    /** 审核、外链状态：已驳回 */
    public static final String REJECTED = "REJECTED";

    /** 资源上架 */
    public static final String SHELF_ON = "ON";
    /** 资源下架 */
    public static final String SHELF_OFF = "OFF";

    /** 账号正常 */
    public static final String ACTIVE = "ACTIVE";
    /** 账号停用 */
    public static final String DISABLED = "DISABLED";

    /** 教学资源 */
    public static final String TYPE_TEACHING = Enums.ResourceType.TEACHING.name();
    /** 竞赛资料 */
    public static final String TYPE_COMPETITION = Enums.ResourceType.COMPETITION.name();

    private Statuses() {
    }
}
