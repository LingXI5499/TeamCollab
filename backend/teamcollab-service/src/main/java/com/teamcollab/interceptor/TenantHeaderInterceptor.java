package com.teamcollab.interceptor;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.TenantException;
import com.teamcollab.properties.TenantProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 租户头拦截器：解析 {@code X-Tenant-Id} 并设置 {@link TenantContext}。
 * <p>
 * <b>核心职责是防跨租户</b>：如果 Token 里已经带了租户，而请求头写了另一个租户，
 * 直接 403。否则用户改个 header 就能看别人团队的数据。
 * <p>
 * 不加 {@code @Component}：由 WebMvcConfig 显式注册，避免被 Spring MVC 自动扫描成
 * 全局拦截器（那样会连静态资源也拦）。
 */
public class TenantHeaderInterceptor implements HandlerInterceptor {

    private final TenantProperties properties;

    public TenantHeaderInterceptor(TenantProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        LoginUser user = UserContext.get();
        Long tokenTenantId = user == null ? null : user.getTenantId();

        String header = request.getHeader(properties.getHeaderName());
        Long headerTenantId = parse(header);

        if (headerTenantId != null && tokenTenantId != null && !headerTenantId.equals(tokenTenantId)) {
            throw TenantException.crossTenant();
        }

        Long effective = headerTenantId != null ? headerTenantId : tokenTenantId;

        // 平台账号本身不属于任何租户：客服工单台、平台审计这类跨租户入口
        // 不能强制要求 X-Tenant-Id，否则跨租户查询永远进不来。
        // 数据范围由 Mapper 的跨租户 SQL 与平台权限码控制，不依赖租户头。
        boolean platformAdmin = user != null && user.isPlatformAdmin();
        if (effective == null && properties.isRequired() && requiresTenant(request) && !platformAdmin) {
            throw TenantException.missing();
        }

        if (effective != null) {
            TenantContext.set(effective);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
    }

    /**
     * 哪些路径必须有租户。登录、注册、平台后台接口不需要。
     * 阶段 0 用前缀判断，线 1/2/3 加接口时若发现误判，改这里而不是在各 Controller 里加判断。
     */
    private boolean requiresTenant(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/teams")
                || path.startsWith("/api/projects")
                || path.startsWith("/api/tasks")
                || path.startsWith("/api/plans")
                || path.startsWith("/api/docs")
                || path.startsWith("/api/files")
                || path.startsWith("/api/channels")
                || path.startsWith("/api/support")
                || path.startsWith("/api/billing")
                || path.startsWith("/api/notifications")
                || path.startsWith("/api/audit-logs")
                || path.startsWith("/api/exports")
                || path.startsWith("/api/search")
                || path.startsWith("/api/phases");
    }

    private Long parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw TenantException.missing();
        }
    }
}
