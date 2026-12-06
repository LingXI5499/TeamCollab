package com.teamcollab.smoke;

import com.teamcollab.context.TokenPayload;
import com.teamcollab.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 三线合并后的冒烟测试：按真实 HTTP 路径逐条打过去，只断言"没有 5xx"。
 *
 * 为什么只卡 5xx：
 *   权限码是否授予取决于种子数据里的角色配置，403 是合法结果；
 *   但 500 一定意味着合并后装配坏了（重复 Bean、SQL 列不存在、Mapper 命名空间错位）。
 *   合并冲突最典型的症状就是启动能过、一调接口就 500，所以这层比单元测试更贴近事故现场。
 *
 * 覆盖三条线的代表接口：
 *   线 1：/api/users/me、/api/users/me/permissions、/api/sessions
 *   线 2：/api/projects、/api/plans/weeks
 *   线 3：/api/billing/plans、/api/notices、/api/exports、/api/platform/plans
 *
 * 运行前提：MySQL 已导入 01-schema.sql + 03-seed.sql；Redis 可用。
 *   mvn -pl teamcollab-service test -Dtest=CrossLineSmokeIT -DDB_PASSWORD=***
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "teamcollab.mq.mode=memory",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class CrossLineSmokeIT {

    private static final Long TENANT_ID = 1L;
    private static final Long MEMBER_ID = 1L;

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private JwtUtil jwtUtil;

    @Test
    @DisplayName("三线代表接口全部可访问且无 5xx")
    void allLinesRespondWithoutServerError() {
        String token = accessToken();

        List<String> paths = List.of(
                // 线 1：账号与权限
                "/api/users/me",
                "/api/users/me/permissions",
                "/api/users/me/menus",
                // 线 2：项目与计划
                "/api/projects",
                "/api/plans/weeks",
                // 线 3：商业化与协作
                "/api/billing/plans",
                "/api/billing/orders",
                "/api/notices",
                "/api/exports",
                "/api/audit-logs",
                "/api/platform/plans"
        );

        List<String> failures = new ArrayList<>();
        StringBuilder report = new StringBuilder("\n接口状态：\n");
        for (String path : paths) {
            ResponseEntity<String> response = get(path, token);
            HttpStatus status = (HttpStatus) response.getStatusCode();
            report.append("  ").append(path).append(" → ").append(status.value()).append('\n');
            if (status.is5xxServerError()) {
                failures.add(path + " → " + status.value() + " " + truncate(response.getBody()));
            }
        }
        System.out.println(report);

        assertTrue(failures.isEmpty(), "以下接口在合并后返回 5xx：\n" + String.join("\n", failures));
    }

    @Test
    @DisplayName("当前用户接口返回 200：鉴权链路与数据库都通")
    void meEndpointWorks() {
        ResponseEntity<String> response = get("/api/users/me", accessToken());
        assertEquals(HttpStatus.OK, response.getStatusCode(), "body=" + truncate(response.getBody()));
        assertTrue(response.getBody() != null && response.getBody().contains("principalType"),
                "返回体不像用户资料：" + truncate(response.getBody()));
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.set("X-Tenant-Id", String.valueOf(TENANT_ID));
        return restTemplate.exchange("http://127.0.0.1:" + port + path, HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
    }

    private String accessToken() {
        TokenPayload payload = new TokenPayload();
        payload.setSubjectId(MEMBER_ID);
        payload.setPrincipalType("TENANT_MEMBER");
        payload.setTenantId(TENANT_ID);
        payload.setTenantMemberId(MEMBER_ID);
        payload.setUserName("冒烟用户");
        payload.setSessionId("smoke-session");
        payload.setTokenType("ACCESS");
        payload.setJwtId("smoke-jti-" + System.currentTimeMillis());
        return jwtUtil.createAccessToken(payload);
    }

    private String truncate(String body) {
        if (body == null) {
            return "null";
        }
        return body.length() > 300 ? body.substring(0, 300) + "…" : body;
    }
}
