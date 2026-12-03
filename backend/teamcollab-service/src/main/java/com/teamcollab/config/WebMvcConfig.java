package com.teamcollab.config;

import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.teamcollab.interceptor.ProjectContextInterceptor;
import com.teamcollab.interceptor.TenantAccessInterceptor;
import com.teamcollab.interceptor.TenantHeaderInterceptor;
import com.teamcollab.properties.TenantProperties;
import com.teamcollab.service.tenant.TenantAccessService;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 层配置：跨域、拦截器、Long 序列化。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final TenantProperties tenantProperties;
    private final ProjectContextInterceptor projectContextInterceptor;
    private final TenantAccessService tenantAccessService;

    public WebMvcConfig(TenantProperties tenantProperties,
                        @Lazy ProjectContextInterceptor projectContextInterceptor,
                        TenantAccessService tenantAccessService) {
        this.tenantProperties = tenantProperties;
        this.projectContextInterceptor = projectContextInterceptor;
        this.tenantAccessService = tenantAccessService;
    }

    /**
     * 跨域：前后端分离部署，前端 dev 用 Vite 代理，生产用 Nginx 同域。
     * <p>
     * 这里放开的是本地开发与预发域名；生产环境应改成白名单，不要用 {@code *}
     * 配合 {@code allowCredentials(true)}（浏览器会直接拒绝这种组合）。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("X-Trace-Id")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 租户拦截器：只拦 /api/**，不碰静态资源与 actuator。
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TenantHeaderInterceptor(tenantProperties))
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/sessions",
                        "/api/sessions/current",
                        "/api/users",
                        "/api/verification-codes",
                        "/api/verification-code-checks");
        // 项目上下文必须排在租户之后：先确定团队，再补项目角色权限
        registry.addInterceptor(projectContextInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/sessions",
                        "/api/sessions/current",
                        "/api/users",
                        "/api/verification-codes",
                        "/api/verification-code-checks");
        // 最后校验租户是否已充值/未过期；平台账号与个人资料、订单支付入口自动放行
        registry.addInterceptor(new TenantAccessInterceptor(tenantAccessService))
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/sessions",
                        "/api/sessions/current",
                        "/api/users",
                        "/api/verification-codes",
                        "/api/verification-code-checks");
    }

    /**
     * 全局 Long → String。
     * <p>
     * 雪花 ID 是 19 位，超过 JS 的 2^53 安全整数，直接返回数字前端会丢精度。
     * 这里全局注册，业务代码不必每个字段加 {@code @JsonSerialize}。
     * <p>
     * 代价：前端拿到的 ID 都是字符串，拼接 URL 时不要再做 {@code +1} 之类的运算。
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer longToStringCustomizer() {
        return builder -> {
            // 这里不能直接用 builder.modules(...)：那是"替换全部模块"，
            // 会把 Spring Boot 默认注册的 JavaTimeModule 一起冲掉，
            // 导致 LocalDateTime 响应全部 500。改为在构建完成后显式注册。
            builder.postConfigurer(mapper -> {
                mapper.registerModule(new JavaTimeModule());
                SimpleModule module = new SimpleModule();
                module.addSerializer(Long.class, ToStringSerializer.instance);
                module.addSerializer(Long.TYPE, ToStringSerializer.instance);
                mapper.registerModule(module);
            });
        };
    }
}
