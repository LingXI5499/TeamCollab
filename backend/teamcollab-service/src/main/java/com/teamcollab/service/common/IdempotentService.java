package com.teamcollab.service.common;

import com.teamcollab.constant.RedisKeyConstant;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

/**
 * 幂等控制：基于 Redis SETNX。
 * <p>
 * 三个使用场景，语义相同但 TTL 不同：
 * <table border="1">
 *   <tr><th>场景</th><th>biz</th><th>key</th><th>TTL</th></tr>
 *   <tr><td>下单</td><td>order</td><td>前端幂等键</td><td>24h</td></tr>
 *   <tr><td>支付回调</td><td>pay</td><td>渠道流水号</td><td>24h</td></tr>
 *   <tr><td>MQ 消费</td><td>mq</td><td>eventId</td><td>7d</td></tr>
 * </table>
 * <p>
 * <b>这只是第一层</b>。数据库唯一键（{@code uk_idem}、{@code uk_order_active}）是第二层，
 * 状态机单向流转是第三层。Redis 挂了还有后两层兜着。
 * <p>
 * <b>注意</b>：先写 Redis 再执行业务。如果业务失败，应该删掉这个键让用户能重试；
 * 不删的话用户 24 小时内都无法重试同一笔。
 */
public class IdempotentService {

    private final StringRedisTemplate redisTemplate;

    public IdempotentService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试占用幂等键。
     *
     * @return true 表示首次请求，可以继续执行业务；false 表示重复请求，应直接返回上次结果或提示重复
     */
    public boolean tryAcquire(String biz, String key, Duration ttl) {
        if (key == null || key.isBlank()) {
            // 没有幂等键就不做幂等，属于调用方问题，不在这里抛错
            return true;
        }
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(RedisKeyConstant.idempotent(biz, key), "1", ttl);
        return Boolean.TRUE.equals(acquired);
    }

    /** 业务失败时释放，让用户可以重试 */
    public void release(String biz, String key) {
        if (key != null && !key.isBlank()) {
            redisTemplate.delete(RedisKeyConstant.idempotent(biz, key));
        }
    }
}
