package com.teamcollab.exception;

/**
 * 租户上下文异常：缺少租户、跨租户访问、租户状态异常。
 * <p>
 * 统一映射为 403（不区分"资源不存在"与"无权限"，避免探测）。见 docs/api-design.md §1「安全约定」。
 */
public class TenantException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public TenantException(String message) {
        super(message);
    }

    public static TenantException missing() {
        return new TenantException("缺少租户上下文，请携带 X-Tenant-Id");
    }

    public static TenantException crossTenant() {
        return new TenantException("无权访问该租户的数据");
    }

    public static TenantException suspended() {
        return new TenantException("租户已停用，请联系管理员");
    }
}
