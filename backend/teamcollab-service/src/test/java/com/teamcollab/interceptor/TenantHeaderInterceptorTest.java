package com.teamcollab.interceptor;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.TenantException;
import com.teamcollab.properties.TenantProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 租户头拦截器：平台跨租户入口放行、租户用户缺头/跨头拒绝。
// 这三条是客服工单台与数据隔离的边界，改动拦截器必须回归。
class TenantHeaderInterceptorTest {

    private TenantHeaderInterceptor interceptor;

    @BeforeEach
    void setUp() {
        TenantProperties properties = new TenantProperties();
        properties.setRequired(true);
        interceptor = new TenantHeaderInterceptor(properties);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void platformAdminCanCallCrossTenantEndpointWithoutHeader() throws Exception {
        LoginUser user = new LoginUser();
        user.setPrincipalType("PLATFORM_ADMIN");
        user.setPrincipalId(100L);
        UserContext.set(user);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/support/tickets/all");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void tenantMemberFallsBackToTokenTenantWhenHeaderMissing() throws Exception {
        LoginUser user = new LoginUser();
        user.setPrincipalType("TENANT_MEMBER");
        user.setTenantId(1L);
        UserContext.set(user);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void tenantMemberWithAnotherTenantHeaderIsRejected() {
        LoginUser user = new LoginUser();
        user.setPrincipalType("TENANT_MEMBER");
        user.setTenantId(1L);
        UserContext.set(user);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
        request.addHeader("X-Tenant-Id", "2");
        assertThrows(TenantException.class,
                () -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }
}
