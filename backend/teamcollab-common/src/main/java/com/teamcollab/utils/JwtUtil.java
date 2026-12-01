package com.teamcollab.utils;

import com.teamcollab.constant.AuthConstant;
import com.teamcollab.context.TokenPayload;
import com.teamcollab.exception.AuthException;
import com.teamcollab.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与解析。
 * <p>
 * 只负责"加密/解密"，不查库、不碰 Redis。黑名单与会话校验在 Filter 里做，
 * 这样改"是否允许该 token 通过"不用动 JwtUtil。
 */
public class JwtUtil {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtUtil(JwtProperties properties) {
        this.properties = properties;
        byte[] bytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "teamcollab.jwt.secret 至少需要 32 字节（当前 " + bytes.length + " 字节），"
                            + "HMAC-SHA256 会拒绝更短的密钥");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String createAccessToken(TokenPayload payload) {
        return create(payload, AuthConstant.TOKEN_ACCESS, properties.getAccessTtl().toSeconds());
    }

    public String createRefreshToken(TokenPayload payload) {
        return create(payload, AuthConstant.TOKEN_REFRESH, properties.getRefreshTtl().toSeconds());
    }

    private String create(TokenPayload payload, String tokenType, long ttlSeconds) {
        Instant now = Instant.now();
        String jwtId = payload.getJwtId() == null ? UUID.randomUUID().toString().replace("-", "") : payload.getJwtId();
        return Jwts.builder()
                .setId(jwtId)
                .setSubject(String.valueOf(payload.getSubjectId()))
                .setIssuer(properties.getIssuer())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(ttlSeconds)))
                .claim("pt", payload.getPrincipalType())
                .claim("tid", payload.getTenantId())
                .claim("mid", payload.getTenantMemberId())
                .claim("un", payload.getUserName())
                .claim("sid", payload.getSessionId())
                .claim("tt", tokenType)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 解析并校验签名与过期。
     *
     * @throws AuthException 签名错误、格式错误（401）；过期单独区分，便于前端触发刷新
     */
    public TokenPayload parse(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return toPayload(claims);
        } catch (ExpiredJwtException e) {
            throw AuthException.expired();
        } catch (JwtException | IllegalArgumentException e) {
            throw AuthException.unauthorized();
        }
    }

    private TokenPayload toPayload(Claims claims) {
        TokenPayload payload = new TokenPayload();
        payload.setJwtId(claims.getId());
        String subject = claims.getSubject();
        payload.setSubjectId(subject == null ? null : Long.valueOf(subject));
        payload.setPrincipalType(claimString(claims, "pt"));
        payload.setTenantId(claimLong(claims, "tid"));
        payload.setTenantMemberId(claimLong(claims, "mid"));
        payload.setUserName(claimString(claims, "un"));
        payload.setSessionId(claimString(claims, "sid"));
        payload.setTokenType(claimString(claims, "tt"));
        return payload;
    }

    private static String claimString(Claims claims, String name) {
        Object value = claims.get(name);
        return value == null ? null : String.valueOf(value);
    }

    private static Long claimLong(Claims claims, String name) {
        Object value = claims.get(name);
        if (value == null) {
            return null;
        }
        return value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value));
    }

    /** access token 有效期（秒），登录接口要回给前端 */
    public long accessTtlSeconds() {
        return properties.getAccessTtl().toSeconds();
    }

    /** refresh token 有效期（秒），写 user_session.expires_at 用 */
    public long refreshTtlSeconds() {
        return properties.getRefreshTtl().toSeconds();
    }
}
