package com.teamcollab.context;

/**
 * 租户上下文，供 MyBatis-Plus 的租户拦截器注入 {@code tenant_id = ?}。
 * <p>
 * 与 {@link UserContext} 分开的原因：有些场景（定时任务、MQ 消费）没有登录主体，
 * 但仍需要指定租户过滤。这时只设 TenantContext，不设 UserContext。
 * <p>
 * 注意：业务代码不应直接读它来拼 SQL 条件——租户条件由拦截器统一注入，
 * 手写会与拦截器叠加成 {@code tenant_id = ? AND tenant_id = ?}。
 */
public final class TenantContext {

    private static final ThreadLocal<Long> HOLDER = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(Long tenantId) {
        HOLDER.set(tenantId);
    }

    public static Long get() {
        return HOLDER.get();
    }

    /** 需要在无登录态场景（Job / Listener）临时指定租户 */
    public static void runAs(Long tenantId, Runnable action) {
        Long previous = HOLDER.get();
        try {
            HOLDER.set(tenantId);
            action.run();
        } finally {
            if (previous == null) {
                HOLDER.remove();
            } else {
                HOLDER.set(previous);
            }
        }
    }

    public static void clear() {
        HOLDER.remove();
    }
}
