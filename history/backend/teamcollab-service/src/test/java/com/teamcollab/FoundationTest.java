package com.teamcollab;

import com.teamcollab.exception.AuthException;
import com.teamcollab.properties.JwtProperties;
import com.teamcollab.context.TokenPayload;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 阶段 0 的地基单测：JWT 与雪花 ID。
 * <p>
 * 为什么这两个必须有测试：它们一旦出错，表现是"随机某个用户登录失败"或
 * "主键冲突"，线上极难复现。用单测把行为钉死。
 */
class FoundationTest {

    private static final String SECRET = "test-secret-key-with-32-bytes-min!!";

    private JwtUtil newJwtUtil(Duration accessTtl) {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setAccessTtl(accessTtl);
        props.setRefreshTtl(Duration.ofDays(30));
        props.setIssuer("teamcollab");
        return new JwtUtil(props);
    }

    private TokenPayload samplePayload() {
        TokenPayload p = new TokenPayload();
        p.setSubjectId(12L);
        p.setPrincipalType("TENANT_MEMBER");
        p.setTenantId(1L);
        p.setTenantMemberId(12L);
        p.setUserName("林知远");
        p.setSessionId("session-abc");
        return p;
    }

    @Test
    @DisplayName("Access Token 签发后能解析回原字段")
    void accessTokenRoundTrip() {
        JwtUtil jwt = newJwtUtil(Duration.ofHours(2));
        String token = jwt.createAccessToken(samplePayload());

        TokenPayload parsed = jwt.parse(token);

        assertEquals(12L, parsed.getSubjectId());
        assertEquals("TENANT_MEMBER", parsed.getPrincipalType());
        assertEquals(1L, parsed.getTenantId());
        assertEquals(12L, parsed.getTenantMemberId());
        assertEquals("林知远", parsed.getUserName());
        assertEquals("session-abc", parsed.getSessionId());
        assertEquals("access", parsed.getTokenType());
    }

    @Test
    @DisplayName("Refresh Token 的 tokenType 与 Access 不同，不能混用")
    void refreshTokenHasDifferentType() {
        JwtUtil jwt = newJwtUtil(Duration.ofHours(2));
        TokenPayload parsed = jwt.parse(jwt.createRefreshToken(samplePayload()));
        assertEquals("refresh", parsed.getTokenType());
    }

    @Test
    @DisplayName("被篡改的 Token 解析失败（401），不会解出别人的身份")
    void tamperedTokenRejected() {
        JwtUtil jwt = newJwtUtil(Duration.ofHours(2));
        String token = jwt.createAccessToken(samplePayload());
        String tampered = token.substring(0, token.length() - 4) + "aaaa";

        assertThrows(AuthException.class, () -> jwt.parse(tampered));
    }

    @Test
    @DisplayName("用另一个密钥签发的 Token 解析失败")
    void tokenFromOtherSecretRejected() {
        JwtUtil issuer = newJwtUtil(Duration.ofHours(2));
        JwtProperties other = new JwtProperties();
        other.setSecret("another-secret-key-with-32-bytes!!");
        JwtUtil verifier = new JwtUtil(other);

        String token = issuer.createAccessToken(samplePayload());
        assertThrows(AuthException.class, () -> verifier.parse(token));
    }

    @Test
    @DisplayName("过期的 Token 解析失败")
    void expiredTokenRejected() {
        // 负数 TTL 签出来的就是已过期的 Token
        JwtUtil jwt = newJwtUtil(Duration.ofSeconds(-10));
        String token = jwt.createAccessToken(samplePayload());
        assertThrows(AuthException.class, () -> jwt.parse(token));
    }

    @Test
    @DisplayName("密钥不足 32 字节时启动即失败，不留到运行期才报错")
    void shortSecretRejectedAtConstruction() {
        JwtProperties props = new JwtProperties();
        props.setSecret("too-short");
        assertThrows(IllegalStateException.class, () -> new JwtUtil(props));
    }

    @Test
    @DisplayName("雪花 ID：单实例内不重复且单调递增")
    void snowflakeUniqueAndMonotonic() {
        IdGenerator generator = new IdGenerator(1, 1);
        Set<Long> ids = new HashSet<>();
        long previous = -1;

        for (int i = 0; i < 20000; i++) {
            long id = generator.nextId();
            assertTrue(ids.add(id), "出现重复 ID：" + id);
            assertTrue(id > previous, "ID 未递增：" + previous + " -> " + id);
            previous = id;
        }
        assertEquals(20000, ids.size());
    }

    @Test
    @DisplayName("不同 workerId 生成的 ID 不冲突")
    void differentWorkersDoNotCollide() {
        IdGenerator a = new IdGenerator(1, 1);
        IdGenerator b = new IdGenerator(2, 1);
        Set<Long> all = new HashSet<>();
        for (int i = 0; i < 5000; i++) {
            assertTrue(all.add(a.nextId()));
            assertTrue(all.add(b.nextId()));
        }
        assertEquals(10000, all.size());
    }

    @Test
    @DisplayName("雪花 ID 可反解出时间戳，便于排查数据写入时间")
    void timestampIsRecoverable() {
        IdGenerator generator = new IdGenerator(1, 1);
        long before = System.currentTimeMillis();
        long id = generator.nextId();
        long after = System.currentTimeMillis();

        long ts = IdGenerator.timestampOf(id);
        assertTrue(ts >= before - 1 && ts <= after + 1, "反解时间戳偏差过大：" + ts);
        assertNotEquals(0L, id);
    }
}
