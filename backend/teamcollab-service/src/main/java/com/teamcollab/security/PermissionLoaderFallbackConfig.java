package com.teamcollab.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.Set;

/**
 * 阶段 0 的占位实现：不返回任何权限。
 * <p>
 * 存在的意义是让 SecurityConfig 与切面能编译、能启动，不至于因为"还没有权限查询"而卡住。
 * 线 1 实现真实的 {@code RbacPermissionLoader} 后，本 Bean 因
 * {@code @ConditionalOnMissingBean} 自动让位，<b>删掉它也可以</b>。
 * <p>
 * 注意：占位实现返回空集，意味着所有 {@code @RequirePerm} 接口都会 403。
 * 阶段 0 没有业务接口，不影响启动验证；线 1 开工第一件事就是替换它。
 */
@Configuration
public class PermissionLoaderFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(PermissionLoader.class)
    public PermissionLoader noopPermissionLoader() {
        return new PermissionLoader() {
            @Override
            public Set<String> load(String principalType, Long principalId, Long tenantId) {
                return Collections.emptySet();
            }
        };
    }
}
