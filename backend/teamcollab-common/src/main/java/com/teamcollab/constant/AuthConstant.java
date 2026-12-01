package com.teamcollab.constant;

/**
 * 认证相关常量。三个请求头的名字在这里定死，前端与网关都对它。
 */
public final class AuthConstant {

    private AuthConstant() {
    }

    /** 认证头 */
    public static final String HEADER_AUTHORIZATION = "Authorization";

    /** Token 前缀，注意后面有一个空格 */
    public static final String BEARER_PREFIX = "Bearer ";

    /** 租户头：切换团队时前端带上 */
    public static final String HEADER_TENANT = "X-Tenant-Id";

    /** 链路 ID：由网关或前端生成，贯穿一次请求 */
    public static final String HEADER_TRACE = "X-Trace-Id";

    /** 主体类型 */
    public static final String PRINCIPAL_PLATFORM = "PLATFORM_ADMIN";
    public static final String PRINCIPAL_TENANT = "TENANT_MEMBER";

    /** Token 类型 */
    public static final String TOKEN_ACCESS = "access";
    public static final String TOKEN_REFRESH = "refresh";

    /** 团队角色 */
    public static final String ROLE_OWNER = "OWNER";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MEMBER = "MEMBER";

    /** 会话状态 */
    public static final String SESSION_ACTIVE = "ACTIVE";
    public static final String SESSION_REVOKED = "REVOKED";
}
