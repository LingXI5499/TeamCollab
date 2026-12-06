package com.teamtask.security;

import com.teamtask.common.context.LoginUser;
import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.enums.UserType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

@Component
public class JwtUtils {

    @Value("${teamtask.jwt.secret}")
    private String secret;

    @Value("${teamtask.jwt.expire-hours:72}")
    private long expireHours;

    private Key key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generate(LoginUser user) {
        Date now = new Date();
        Date expire = new Date(now.getTime() + expireHours * 3600_000L);
        return Jwts.builder()
                .setSubject(String.valueOf(user.getUserId()))
                .claim("tid", user.getTenantId())
                .claim("uname", user.getUsername())
                .claim("nickname", user.getNickname())
                .claim("utype", user.getUserType() == null ? null : user.getUserType().name())
                .claim("role", user.getRole() == null ? null : user.getRole().name())
                .setIssuedAt(now)
                .setExpiration(expire)
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    public LoginUser parse(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(key())
                .build()
                .parseClaimsJws(token)
                .getBody();
        Long tenantId = claims.get("tid") == null ? null : ((Number) claims.get("tid")).longValue();
        String role = claims.get("role", String.class);
        String userType = claims.get("utype", String.class);
        return LoginUser.builder()
                .userId(Long.valueOf(claims.getSubject()))
                .tenantId(tenantId)
                .username(claims.get("uname", String.class))
                .nickname(claims.get("nickname", String.class))
                .userType(userType == null ? null : UserType.valueOf(userType))
                .role(role == null ? null : MemberRole.valueOf(role))
                .build();
    }
}
