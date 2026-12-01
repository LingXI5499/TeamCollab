package com.teamcollab.context;

import java.io.Serializable;

/**
 * JWT 载荷。只放"每次请求都要用、且不会频繁变"的字段。
 * <p>
 * <b>不放权限码集合</b>：权限会变，塞进 Token 会导致改了角色要等 Token 过期才生效。
 * 权限由服务端查库/查缓存装载到 {@link LoginUser#getPermissions()}。
 */
public class TokenPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主题：主体 ID */
    private Long subjectId;

    /** PLATFORM_ADMIN / TENANT_MEMBER */
    private String principalType;

    private Long tenantId;

    private Long tenantMemberId;

    private String userName;

    /** 会话 ID，登出时按它拉黑 */
    private String sessionId;

    /** token 类型：access / refresh */
    private String tokenType;

    /** 唯一 ID，用于黑名单（jti） */
    private String jwtId;

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public String getPrincipalType() {
        return principalType;
    }

    public void setPrincipalType(String principalType) {
        this.principalType = principalType;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }

    public Long getTenantMemberId() {
        return tenantMemberId;
    }

    public void setTenantMemberId(Long tenantMemberId) {
        this.tenantMemberId = tenantMemberId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getTokenType() {
        return tokenType;
    }

    public void setTokenType(String tokenType) {
        this.tokenType = tokenType;
    }

    public String getJwtId() {
        return jwtId;
    }

    public void setJwtId(String jwtId) {
        this.jwtId = jwtId;
    }
}
