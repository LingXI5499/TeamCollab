package com.teamcollab.config;

import com.teamcollab.aspect.RequirePermAspect;
import com.teamcollab.service.common.IdempotentService;
import com.teamcollab.properties.JwtProperties;
import com.teamcollab.properties.MqProperties;
import com.teamcollab.properties.PageProperties;
import com.teamcollab.properties.TenantProperties;
import com.teamcollab.security.PermissionLoader;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 基础 Bean 装配。
 * <p>
 * 三个 properties 类都在 common 模块，通过 {@code @EnableConfigurationProperties} 激活；
 * 不写 {@code @Component}，避免 common 反向依赖 Spring 的扫描路径。
 */
@Configuration
@EnableConfigurationProperties({
        JwtProperties.class,
        TenantProperties.class,
        PageProperties.class,
        MqProperties.class
})
public class BeanConfig {

    /**
     * JWT 工具。
     * <p>
     * 不标 {@code @Component}：它需要构造参数校验（secret 长度），用显式 Bean 更清楚。
     */
    @Bean
    public JwtUtil jwtUtil(JwtProperties jwtProperties) {
        return new JwtUtil(jwtProperties);
    }

    /**
     * 雪花 ID 生成器。
     * <p>
     * workerId 与 datacenterId 必须按实例配置，多实例重复会生成重复主键。
     */
    @Bean
    public IdGenerator idGenerator(@Value("${teamcollab.id.worker-id:1}") long workerId,
                                   @Value("${teamcollab.id.datacenter-id:1}") long datacenterId) {
        return new IdGenerator(workerId, datacenterId);
    }

    /** 幂等控制，下单 / 支付回调 / MQ 消费共用 */
    @Bean
    public IdempotentService idempotentService(StringRedisTemplate redisTemplate) {
        return new IdempotentService(redisTemplate);
    }

    /**
     * 权限切面。
     * <p>
     * 显式装配而不是 {@code @Component}：切面依赖 {@link PermissionLoader}，
     * 而装载器的实现由线 1 提供，显式声明能让依赖缺失在启动时就暴露。
     */
    @Bean
    public RequirePermAspect requirePermAspect(PermissionLoader permissionLoader) {
        return new RequirePermAspect(permissionLoader);
    }
}
