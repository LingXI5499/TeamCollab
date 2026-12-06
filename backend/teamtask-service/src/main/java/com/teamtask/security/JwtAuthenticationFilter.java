package com.teamtask.security;

import com.teamtask.common.context.LoginUser;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.UserType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;

    public JwtAuthenticationFilter(JwtUtils jwtUtils) {
        this.jwtUtils = jwtUtils;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String authorization = request.getHeader("Authorization");
            if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")) {
                String token = authorization.substring(7);
                try {
                    LoginUser loginUser = jwtUtils.parse(token);
                    UserContext.set(loginUser);
                    if (loginUser.getTenantId() != null) {
                        TenantContext.setTenantId(loginUser.getTenantId());
                    }
                    List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                    if (loginUser.getUserType() == UserType.PLATFORM) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_PLATFORM"));
                    } else {
                        authorities.add(new SimpleGrantedAuthority("ROLE_TENANT"));
                        if (loginUser.getRole() != null) {
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + loginUser.getRole().name()));
                        }
                    }
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                } catch (Exception ignored) {
                    SecurityContextHolder.clearContext();
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
            UserContext.clear();
        }
    }
}
