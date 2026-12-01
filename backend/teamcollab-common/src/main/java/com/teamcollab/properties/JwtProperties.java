package com.teamcollab.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * JWT 配置。
 *
 * <pre>
 * teamcollab:
 *   jwt:
 *     secret: ${JWT_SECRET}          # 必须 ≥32 字节，生产用环境变量注入
 *     access-ttl: 2h
 *     refresh-ttl: 30d
 *     issuer: teamcollab
 * </pre>
 */
@ConfigurationProperties(prefix = "teamcollab.jwt")
public class JwtProperties {

    /** 签名密钥，HMAC-SHA256 要求 ≥32 字节 */
    private String secret = "REPLACE_WITH_AT_LEAST_32_BYTES_SECRET_KEY";

    /** access token 有效期。短一点更安全，前端靠 refresh 续期 */
    private Duration accessTtl = Duration.ofHours(2);

    /** refresh token 有效期 */
    private Duration refreshTtl = Duration.ofDays(30);

    /** 签发者，写进 iss */
    private String issuer = "teamcollab";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public Duration getAccessTtl() {
        return accessTtl;
    }

    public void setAccessTtl(Duration accessTtl) {
        this.accessTtl = accessTtl;
    }

    public Duration getRefreshTtl() {
        return refreshTtl;
    }

    public void setRefreshTtl(Duration refreshTtl) {
        this.refreshTtl = refreshTtl;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }
}
