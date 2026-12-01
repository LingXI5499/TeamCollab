package com.teamcollab.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 租户隔离配置。
 *
 * <pre>
 * teamcollab:
 *   tenant:
 *     header-name: X-Tenant-Id
 *     required: true
 *     ignore-tables:      # 平台级表，没有 tenant_id，拦截器必须跳过
 *       - sys_user
 *       - platform_admin
 *       - tenant
 * </pre>
 * <p>
 * <b>坑</b>：表清单漏一个，MyBatis-Plus 会给它拼上 {@code tenant_id = ?}，
 * 直接报 "Unknown column 'tenant_id'"。新增平台级表必须同步加到这里。
 */
@ConfigurationProperties(prefix = "teamcollab.tenant")
public class TenantProperties {

    /** 租户请求头名 */
    private String headerName = "X-Tenant-Id";

    /** 是否强制要求租户头。测试环境可设 false 便于单接口调试 */
    private boolean required = true;

    /** 不需要租户隔离的表 */
    private List<String> ignoreTables = new ArrayList<>();

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    public boolean isRequired() {
        return required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public List<String> getIgnoreTables() {
        return ignoreTables;
    }

    public void setIgnoreTables(List<String> ignoreTables) {
        this.ignoreTables = ignoreTables;
    }
}
