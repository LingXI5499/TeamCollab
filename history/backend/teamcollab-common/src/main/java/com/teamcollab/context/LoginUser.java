package com.teamcollab.context;

import java.io.Serializable;
import java.util.Collections;
import java.util.Set;

/**
 * 已认证的登录主体，放在 {@link UserContext} 里供本次请求使用。
 * <p>
 * 由 {@code JwtAuthenticationFilter} 解析 Token 后填充，业务代码只读取，不修改。
 * <p>
 * <b>permissions 是"本请求已装载的权限码"</b>：登录与切团队时由 Service 查库写入。
 * 切面 {@code @RequirePerm} 直接判断这个集合，不再每次查库。
 */
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** PLATFORM_ADMIN / TENANT_MEMBER */
    private String principalType;

    /** 平台账号为 platform_admin.id，团队成员为 sys_user.id */
    private Long principalId;

    /** tenant_member.id，平台账号为空 */
    private Long tenantMemberId;

    /** 当前租户，平台账号为空 */
    private Long tenantId;

    private String userName;

    /** OWNER / ADMIN / MEMBER，平台账号为空 */
    private String tenantRole;

    /** 本次会话标识，对应 user_session.session_id */
    private String sessionId;

    /** 权限版本号，用于判断缓存是否过期 */
    private long rbacVersion;

    /** 已装载的权限码集合 */
    private Set<String> permissions = Collections.emptySet();

    public boolean isPlatformAdmin() {
        return "PLATFORM_ADMIN".equals(principalType);
    }

    public boolean isTenantMember() {
        return "TENANT_MEMBER".equals(principalType);
    }

    /** 是否拥有某个权限码 */
    public boolean hasPermission(String permCode) {
        return permCode != null && permissions.contains(permCode);
    }

    /** 必须属于某个租户，否则拒绝（平台账号访问租户接口时用） */
    public Long requireTenantId() {
        if (tenantId == null) {
            throw new com.teamcollab.exception.TenantException("当前账号未选择团队，请先切换团队");
        }
        return tenantId;
    }

    public String getPrincipalType() {
        return principalType;
    }

    public void setPrincipalType(String principalType) {
        this.principalType = principalType;
    }

    public Long getPrincipalId() {
        return principalId;
    }

    public void setPrincipalId(Long principalId) {
        this.principalId = principalId;
    }

    public Long getTenantMemberId() {
        return tenantMemberId;
    }

    public void setTenantMemberId(Long tenantMemberId) {
        this.tenantMemberId = tenantMemberId;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getTenantRole() {
        return tenantRole;
    }

    public void setTenantRole(String tenantRole) {
        this.tenantRole = tenantRole;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public long getRbacVersion() {
        return rbacVersion;
    }

    public void setRbacVersion(long rbacVersion) {
        this.rbacVersion = rbacVersion;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public void setPermissions(Set<String> permissions) {
        this.permissions = permissions == null ? Collections.emptySet() : permissions;
    }
}
