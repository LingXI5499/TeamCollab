package com.teamcollab.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.teamcollab.properties.PageProperties;
import com.teamcollab.properties.TenantProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件装配。
 * <p>
 * <b>顺序很重要</b>：租户拦截器必须在分页拦截器之前。反过来的话，分页的 count SQL
 * 会先被生成，租户条件加不进去，导致总数与实际数据不一致（分页显示 100 条，总数却是全库）。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(TenantProperties tenantProperties,
                                                         PageProperties pageProperties) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 1) 多租户：给每条 SQL 追加 tenant_id = ?
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(
                new TenantLineHandlerImpl(tenantProperties)));

        // 2) 分页：上限由 maxLimit 兜住，前端传多大都不会拉全表
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(pageProperties.getMaxSize());
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);

        return interceptor;
    }
}
