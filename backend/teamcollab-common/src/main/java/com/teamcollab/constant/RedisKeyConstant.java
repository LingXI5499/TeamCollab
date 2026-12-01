package com.teamcollab.constant;

/**
 * Redis key 统一出口。所有 key 都在这里拼，禁止在业务代码里手写字符串。
 * <p>
 * 命名规则：{@code tc:{env}:{domain}:{type}:{id...}}，对应 database/04-nosql.md 第二章。
 * <p>
 * 分两个实例（见 04-nosql.md §2.5）：
 * <ul>
 *   <li>{@code redis-cache}：可淘汰（allkeys-lru），丢了能回源重建</li>
 *   <li>{@code redis-state}：不可淘汰（noeviction），丢了会踢人下线或幂等失效</li>
 * </ul>
 * 下面的常量按归属实例分组，接入时别接错。
 */
public final class RedisKeyConstant {

    private RedisKeyConstant() {
    }

    /** 全局前缀，{env} 由配置注入 */
    public static final String PREFIX = "tc:";

    // ==================== redis-state（不可淘汰） ====================

    /** refresh token：tc:state:auth:refresh:{principalType}:{id}，TTL 30d */
    public static String refreshToken(String principalType, Long id) {
        return PREFIX + "state:auth:refresh:" + principalType + ":" + id;
    }

    /** access token 黑名单：tc:state:auth:blacklist:{jti}，TTL = 剩余有效期 */
    public static String tokenBlacklist(String jwtId) {
        return PREFIX + "state:auth:blacklist:" + jwtId;
    }

    /** 登录失败次数：tc:state:auth:fail:{account}，TTL 15m，≥5 锁定 */
    public static String loginFail(String account) {
        return PREFIX + "state:auth:fail:" + account;
    }

    /** 幂等键：tc:state:idem:{biz}:{key}，TTL 24h */
    public static String idempotent(String biz, String key) {
        return PREFIX + "state:idem:" + biz + ":" + key;
    }

    /** 分布式锁：tc:state:lock:{name} */
    public static String lock(String name) {
        return PREFIX + "state:lock:" + name;
    }

    /** 接口限流：tc:state:rate:api:{tenantId}:{path}，TTL 1m */
    public static String rateLimit(String tenantId, String path) {
        return PREFIX + "state:rate:api:" + tenantId + ":" + path;
    }

    /** MQ 消费幂等：tc:state:mq:consumed:{consumer}:{eventId}，TTL 7d */
    public static String mqConsumed(String consumer, String eventId) {
        return PREFIX + "state:mq:consumed:" + consumer + ":" + eventId;
    }

    // ==================== redis-cache（可淘汰） ====================

    /** 平台账号权限集合：tc:cache:rbac:perm:P:{adminId} */
    public static String permPlatform(Long adminId) {
        return PREFIX + "cache:rbac:perm:P:" + adminId;
    }

    /** 团队成员权限集合：tc:cache:rbac:perm:T:{tenantId}:{memberId} */
    public static String permTenant(Long tenantId, Long memberId) {
        return PREFIX + "cache:rbac:perm:T:" + tenantId + ":" + memberId;
    }

    /** 项目内权限集合：tc:cache:rbac:perm:J:{projectId}:{memberId}，不跨项目叠加 */
    public static String permProject(Long projectId, Long memberId) {
        return PREFIX + "cache:rbac:perm:J:" + projectId + ":" + memberId;
    }

    /** 权限版本号：tc:cache:rbac:ver:{tenantId}，角色变更 INCR，无 TTL */
    public static String rbacVersion(Long tenantId) {
        return PREFIX + "cache:rbac:ver:" + tenantId;
    }

    /** 菜单树：tc:cache:rbac:menu:{scope}:{roleId} */
    public static String menuTree(String scope, Long roleId) {
        return PREFIX + "cache:rbac:menu:" + scope + ":" + roleId;
    }

    /** 套餐快照：tc:cache:plan:{planCode}，TTL 1h + 抖动 */
    public static String planSnapshot(String planCode) {
        return PREFIX + "cache:plan:" + planCode;
    }

    /** 当前生效订阅：tc:cache:sub:{tenantId}，TTL 5m + 抖动 */
    public static String subscription(Long tenantId) {
        return PREFIX + "cache:sub:" + tenantId;
    }

    /** 群聊频道广播：tc:cache:chat:ch:{channelId}（Pub/Sub，不持久化） */
    public static String chatChannel(String channelId) {
        return PREFIX + "cache:chat:ch:" + channelId;
    }
}
