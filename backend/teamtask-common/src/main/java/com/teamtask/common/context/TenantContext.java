package com.teamtask.common.context;

import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;

import java.util.function.Supplier;

/**
 * 当前请求的租户上下文。MyBatis-Plus 租户拦截器从这里取 tenantId。
 */
public final class TenantContext {

    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> IGNORE = ThreadLocal.withInitial(() -> false);

    private TenantContext() {
    }

    public static void setTenantId(Long tenantId) {
        TENANT_ID.set(tenantId);
    }

    public static Long getTenantId() {
        return TENANT_ID.get();
    }

    public static Long requireTenantId() {
        Long tenantId = TENANT_ID.get();
        if (tenantId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return tenantId;
    }

    public static boolean isIgnore() {
        return Boolean.TRUE.equals(IGNORE.get());
    }

    public static <T> T ignore(Supplier<T> supplier) {
        Boolean old = IGNORE.get();
        IGNORE.set(true);
        try {
            return supplier.get();
        } finally {
            IGNORE.set(old);
        }
    }

    public static void ignore(Runnable runnable) {
        Boolean old = IGNORE.get();
        IGNORE.set(true);
        try {
            runnable.run();
        } finally {
            IGNORE.set(old);
        }
    }

    public static void clear() {
        TENANT_ID.remove();
        IGNORE.remove();
    }
}
