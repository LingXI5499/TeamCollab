package com.teamcollab.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.enums.ResultCode;
import com.teamcollab.interceptor.JwtAuthenticationFilter;
import com.teamcollab.result.Result;
import com.teamcollab.utils.JwtUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

/**
 * 安全配置：无状态 JWT + 方法级权限注解。
 * <p>
 * 三个关键决定：
 * <ul>
 *   <li><b>关闭 Session</b>：前后端分离，登录态在 JWT 里，服务端不存 Session</li>
 *   <li><b>关闭 CSRF</b>：没有 Cookie 承载登录态，CSRF 不成立；开了反而要前端每次带 token</li>
 *   <li><b>401 与 403 分开返回</b>：401 让前端跳登录页，403 只提示无权限，不踢人</li>
 * </ul>
 * 注意：{@code authorizeHttpRequests} 只做"是否登录"的粗粒度控制，
 * 细粒度的权限码校验在 {@code @RequirePerm} 切面里（{@code @EnableMethodSecurity} 已开）。
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** 与 JwtAuthenticationFilter.shouldNotFilter 保持一致 */
    private static final String[] PUBLIC_PATHS = {
            "/api/sessions",
            "/api/sessions/current",
            "/api/users",
            "/api/verification-codes",
            "/api/verification-code-checks",
            // 渠道回调没有登录态，身份靠签名校验（线 3 付款链路的唯一开放接口）
            "/api/payment-notifies",
            "/api/refund-notifies",
            // 签名下载/直传：凭证是 URL 上的 sign + exp，与对象存储预签名 URL 同语义
            "/api/storage/objects",
            "/api/storage/upload",
            "/actuator/health",
            "/ws/**",
            "/error"
    };

    private final ObjectMapper objectMapper;

    public SecurityConfig(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtUtil jwtUtil,
                                                   StringRedisTemplate redisTemplate) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        // 邀请预览与接受是公开入口：链接本身就是凭证；重发仍需登录
                        .requestMatchers(HttpMethod.GET, "/api/invitations/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/invitations/*/accept").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) ->
                                writeError(response, ResultCode.UNAUTHORIZED, "未登录或登录已失效"))
                        .accessDeniedHandler((request, response, e) ->
                                writeError(response, ResultCode.FORBIDDEN, "无权限")))
                .addFilterBefore(new JwtAuthenticationFilter(jwtUtil, redisTemplate, objectMapper),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 密码编码器：BCrypt 自带盐，同一密码每次哈希结果不同，不可逆。
     * <p>
     * 强度 10 是默认值，单次校验约 50ms——够安全，也不会让登录变慢到影响体验。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    private void writeError(HttpServletResponse response, ResultCode code, String message) throws java.io.IOException {
        response.setStatus(code.getCode());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code.getCode(), message)));
    }
}
