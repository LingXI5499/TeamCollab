package com.teamcollab.context;

import com.teamcollab.exception.AuthException;

/**
 * 当前登录主体的线程上下文。
 * <p>
 * <b>写入方</b>：{@code JwtAuthenticationFilter}（请求进入时 set）。
 * <b>清理方</b>：同一个 Filter 的 finally 块（必须 clear，否则线程池复用会串号）。
 * <b>读取方</b>：Service、切面、Mapper 的自动填充。
 * <p>
 * 禁止在 {@code @Async} 线程里直接读——ThreadLocal 不会自动传递，需要显式传入或用
 * {@code TaskDecorator} 复制。这是本项目最容易踩的坑之一。
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /** 可能为 null，用于匿名接口 */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 必须已登录，否则抛 401 */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw AuthException.unauthorized();
        }
        return user;
    }

    /** 当前租户 ID，未选择团队时抛 403 */
    public static Long tenantId() {
        return require().requireTenantId();
    }

    /** 当前团队成员 ID（tenant_member.id），平台账号调用会抛 403 */
    public static Long tenantMemberId() {
        LoginUser user = require();
        if (user.getTenantMemberId() == null) {
            throw new com.teamcollab.exception.TenantException("该操作需要团队成员身份");
        }
        return user.getTenantMemberId();
    }

    public static boolean hasPermission(String permCode) {
        LoginUser user = HOLDER.get();
        return user != null && user.hasPermission(permCode);
    }

    public static void clear() {
        HOLDER.remove();
    }
}
