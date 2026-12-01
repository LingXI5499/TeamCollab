package com.teamcollab.config;

import com.teamcollab.context.TenantContext;
import com.teamcollab.properties.TenantProperties;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.NullValue;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 租户行级隔离：给每条 SQL 自动追加 {@code tenant_id = ?}。
 * <p>
 * <b>什么时候不生效</b>：{@link TenantContext} 为空时（定时任务、MQ 消费、匿名接口）。
 * 这时不追加条件，等同于"全租户可见"——所以无登录态的 Job 必须显式用
 * {@code TenantContext.runAs(tenantId, ...)} 或自己带租户条件。
 * <p>
 * <b>忽略表</b>：见 application.yml 的 {@code teamcollab.tenant.ignore-tables}，
 * 两类表必须列进去——没有 tenant_id 列的、tenant_id 可为空的。漏一个就报
 * {@code Unknown column 'tenant_id'} 或查不到平台数据。
 */
public class TenantLineHandlerImpl implements TenantLineHandler {

    private final Set<String> ignoreTables;
    private final boolean required;

    public TenantLineHandlerImpl(TenantProperties properties) {
        this.ignoreTables = new HashSet<>();
        if (properties.getIgnoreTables() != null) {
            for (String table : properties.getIgnoreTables()) {
                if (table != null && !table.isBlank()) {
                    ignoreTables.add(table.toLowerCase(Locale.ROOT));
                }
            }
        }
        this.required = properties.isRequired();
    }

    @Override
    public Expression getTenantId() {
        Long tenantId = TenantContext.get();
        if (tenantId == null) {
            // required=false 或匿名场景：用 NULL 让条件变成 tenant_id = NULL，
            // 结果为空集而不是报错。真正的兜底在 Service 层的归属校验。
            return new NullValue();
        }
        return new LongValue(tenantId);
    }

    @Override
    public String getTenantIdColumn() {
        return "tenant_id";
    }

    @Override
    public boolean ignoreTable(String tableName) {
        if (tableName == null) {
            return true;
        }
        return ignoreTables.contains(tableName.toLowerCase(Locale.ROOT));
    }

    public boolean isRequired() {
        return required;
    }
}
