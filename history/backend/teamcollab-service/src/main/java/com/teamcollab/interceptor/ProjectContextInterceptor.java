package com.teamcollab.interceptor;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.rbac.RbacMapper;
import com.teamcollab.security.PermissionLoader;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 项目上下文拦截器：请求带 X-Project-Id 时，把该项目的角色权限并入本次请求。
 *
 * 背景：团队身份权限与项目角色权限是两套集合，登录时只装载团队权限；
 * 项目详情、项目角色、项目群聊这些接口声明的是 project:* 权限，如果不补载，
 * 即便是项目负责人也会被 403。这里统一按“团队成员 + 项目成员”双重校验后合并，
 * 不改变控制器上的权限注解，也不放宽项目边界。
 */
@Component
public class ProjectContextInterceptor implements HandlerInterceptor {

    public static final String PROJECT_HEADER = "X-Project-Id";

    private final RbacMapper rbacMapper;
    private final PermissionLoader permissionLoader;

    public ProjectContextInterceptor(RbacMapper rbacMapper, PermissionLoader permissionLoader) {
        this.rbacMapper = rbacMapper;
        this.permissionLoader = permissionLoader;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String rawProjectId = request.getHeader(PROJECT_HEADER);
        if (rawProjectId == null || rawProjectId.isBlank()) {
            return true;
        }
        LoginUser user = UserContext.get();
        // 平台账号没有项目成员身份，跨租户接口不应被项目头影响
        if (user == null || user.isPlatformAdmin() || user.getTenantMemberId() == null) {
            return true;
        }
        Long projectId;
        try {
            projectId = Long.valueOf(rawProjectId.trim());
        } catch (NumberFormatException e) {
            throw BusinessException.badRequest("项目上下文不合法");
        }
        Long memberId = user.getTenantMemberId();
        Set<String> merged = new LinkedHashSet<>();
        Set<String> current = user.getPermissions();
        if (current != null && !current.isEmpty()) {
            merged.addAll(current);
        } else {
            Set<String> tenantPermissions = permissionLoader.load(
                    user.getPrincipalType(), user.getPrincipalId(), user.getTenantId());
            if (tenantPermissions != null) {
                merged.addAll(tenantPermissions);
            }
        }

        // 团队 BOSS 对租户内全部项目有兜底管理权，不要求先被加入项目。
        // JWT 不携带团队角色，这里回查一次，兼容 OWNER / TENANT_OWNER 两种历史口径。
        java.util.List<String> tenantRoles = rbacMapper.selectTenantRoleCodes(memberId);
        if (tenantRoles != null
                && (tenantRoles.contains("OWNER") || tenantRoles.contains("TENANT_OWNER"))) {
            // 非项目成员时按项目内置“项目负责人”角色补权限，保证项目详情、成员管理可用
            merged.addAll(rbacMapper.selectProjectRolePermissions(projectId, "PROJECT_LEAD"));
            user.setPermissions(merged);
            return true;
        }
        if (rbacMapper.selectProjectMemberId(projectId, memberId) == null) {
            throw BusinessException.forbidden("你不是该项目成员");
        }

        merged.addAll(rbacMapper.selectProjectPermissions(projectId, memberId));
        user.setPermissions(merged);
        return true;
    }
}
