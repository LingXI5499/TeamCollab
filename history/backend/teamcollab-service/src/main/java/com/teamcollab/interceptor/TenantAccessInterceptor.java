package com.teamcollab.interceptor;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.service.tenant.TenantAccessService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 租户可用性拦截器：未充值或已过期的团队只能访问登录、个人资料、订单支付等入口，
 * 其余业务接口统一 403，避免"没付钱也能用"。
 */
public class TenantAccessInterceptor implements HandlerInterceptor {

    private final TenantAccessService tenantAccessService;

    public TenantAccessInterceptor(TenantAccessService tenantAccessService) {
        this.tenantAccessService = tenantAccessService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        LoginUser user = UserContext.get();
        if (user == null || user.isPlatformAdmin() || user.getTenantId() == null) {
            return true;
        }

        String path = request.getRequestURI();
        if (isAlwaysAllowed(path)) {
            return true;
        }

        tenantAccessService.requireActive(user.getTenantId());
        return true;
    }

    // 登录态、个人资料、菜单、订单支付不受门槛限制；否则用户连充值入口都进不去
    private boolean isAlwaysAllowed(String path) {
        return path.startsWith("/api/sessions")
                || path.startsWith("/api/users")
                || path.startsWith("/api/verification")
                || path.startsWith("/api/billing")
                || path.startsWith("/api/invitations")
                || path.startsWith("/api/payment-notifies")
                || path.startsWith("/api/platform")
                || path.startsWith("/api/health");
    }
}
