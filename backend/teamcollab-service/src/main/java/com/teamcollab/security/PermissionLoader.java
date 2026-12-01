package com.teamcollab.security;

import java.util.Set;

/**
 * 权限装载器：从库里（或缓存里）取某个主体的权限码集合。
 * <p>
 * 阶段 0 只定义接口，不实现——因为 RBAC 三层的查询属于线 1 的业务范围。
 * <p>
 * <b>实现要求</b>：
 * <ul>
 *   <li>先用 Redis 缓存 {@code tc:cache:rbac:perm:*}，命中直接返回</li>
 *   <li>缓存未命中时查库，并比对 {@code tc:cache:rbac:ver:{tenantId}} 版本号，
 *       版本变化则重建（见 database/04-nosql.md §2.6）</li>
 *   <li>返回空集表示"没有任何权限"，不要返回 null</li>
 * </ul>
 * <p>
 * 切面 {@code RequirePermAspect} 按需调用（懒加载），不为无权限要求的接口浪费一次查询。
 */
public interface PermissionLoader {

    /**
     * 装载权限码集合。
     *
     * @param principalType PLATFORM_ADMIN / TENANT_MEMBER
     * @param principalId   平台账号 ID 或团队成员 ID
     * @param tenantId      当前租户，平台账号可为空
     */
    Set<String> load(String principalType, Long principalId, Long tenantId);

    /**
     * 当前权限版本号。用于判断前端缓存的权限是否过期。
     * 阶段 0 返回 0，线 1 接 Redis 的 {@code tc:cache:rbac:ver:{tenantId}}。
     */
    default long rbacVersion(Long tenantId) {
        return 0L;
    }
}
