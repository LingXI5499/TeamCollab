package com.teamcollab.interceptor;

import com.teamcollab.constant.AuthConstant;
import com.teamcollab.constant.RedisKeyConstant;
import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.TokenPayload;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.AuthException;
import com.teamcollab.utils.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.enums.ResultCode;
import com.teamcollab.result.Result;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * JWT 认证过滤器：解析 Token、填上下文、清上下文。
 * <p>
 * <b>只做认证，不做授权</b>。它回答"你是谁"，不回答"你能不能做这个"。
 * 权限判定在 {@code @RequirePerm} 切面里，按需懒加载——这样没有权限要求的接口
 * 不必浪费一次权限查询。
 * <p>
 * <b>无状态</b>：不创建 Session，不写 Cookie。登出靠 Redis 黑名单 + user_session 置 REVOKED，
 * access token 到期自然失效。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, StringRedisTemplate redisTemplate,
                                   ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // 注意：Filter 抛出的异常不会进 @RestControllerAdvice（那只管 Controller 层），
        // 冒到容器会变成 500。所以认证失败必须在这里直接写 401 并返回。
        try {
            String token = resolveToken(request);
            if (token != null) {
                TokenPayload payload = jwtUtil.parse(token);
                // refresh token 不能当 access token 用，反之亦然
                if (!AuthConstant.TOKEN_ACCESS.equals(payload.getTokenType())) {
                    throw AuthException.unauthorized();
                }
                assertNotBlacklisted(payload);

                LoginUser user = toLoginUser(payload);
                UserContext.set(user);
                TenantContext.set(payload.getTenantId());

                // 让 Spring Security 的 authorizeHttpRequests 认为已认证
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                user, null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + safeRole(user))));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
            chain.doFilter(request, response);
        } catch (AuthException e) {
            writeUnauthorized(response, e.getMessage());
        } finally {
            // 必须清理：线程池复用会串号，导致 A 用户看到 B 用户的数据
            UserContext.clear();
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(AuthConstant.HEADER_AUTHORIZATION);
        if (header == null || !header.startsWith(AuthConstant.BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(AuthConstant.BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    /** 主动登出或管理员强制下线后，旧 access token 进黑名单直到自然过期 */
    private void assertNotBlacklisted(TokenPayload payload) {
        if (payload.getJwtId() == null) {
            return;
        }
        Boolean exists = redisTemplate.hasKey(RedisKeyConstant.tokenBlacklist(payload.getJwtId()));
        if (Boolean.TRUE.equals(exists)) {
            throw AuthException.unauthorized();
        }
    }

    private LoginUser toLoginUser(TokenPayload payload) {
        LoginUser user = new LoginUser();
        user.setPrincipalType(payload.getPrincipalType());
        user.setPrincipalId(payload.getSubjectId());
        user.setTenantId(payload.getTenantId());
        user.setTenantMemberId(payload.getTenantMemberId());
        user.setUserName(payload.getUserName());
        user.setSessionId(payload.getSessionId());
        return user;
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(ResultCode.UNAUTHORIZED.getCode());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.fail(ResultCode.UNAUTHORIZED.getCode(), message)));
    }

    private String safeRole(LoginUser user) {
        return user.getPrincipalType() == null ? "ANONYMOUS" : user.getPrincipalType();
    }

    /**
     * 登录、注册、刷新、验证码、WS 握手这些路径不需要 Access Token。
     * 与 SecurityConfig 的 permitAll 清单保持一致。
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        // 邀请链接公开：GET 预览、匿名 POST 接受不要求登录；
        // 带 token 的接受请求仍要解析身份，否则已有账号的人无法确认邮箱归属
        if (path.startsWith("/api/invitations/")) {
            if ("GET".equalsIgnoreCase(method)) {
                return true;
            }
            if ("POST".equalsIgnoreCase(method) && path.endsWith("/accept")) {
                String authorization = request.getHeader("Authorization");
                return authorization == null || authorization.isBlank();
            }
            return false;
        }
        return ("/api/sessions".equals(path) && "POST".equalsIgnoreCase(method))
                || ("/api/sessions/current".equals(path) && "PUT".equalsIgnoreCase(method))
                || ("/api/users".equals(path) && "POST".equalsIgnoreCase(method))
                || "/api/verification-codes".equals(path)
                || "/api/verification-code-checks".equals(path)
                // 渠道回调：无 JWT，靠签名校验，必须放行给 Controller
                || "/api/payment-notifies".equals(path)
                || "/api/refund-notifies".equals(path)
                // 签名下载/直传：靠 URL 签名与过期时间鉴权
                || "/api/storage/objects".equals(path)
                || "/api/storage/upload".equals(path)
                || path.startsWith("/actuator/")
                || path.startsWith("/ws/")
                || path.startsWith("/error");
    }
}
