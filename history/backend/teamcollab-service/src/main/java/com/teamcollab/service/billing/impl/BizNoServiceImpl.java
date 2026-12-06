package com.teamcollab.service.billing.impl;

import com.teamcollab.service.billing.BizNoService;
import com.teamcollab.utils.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

// 业务单号生成实现。
// Redis INCR 保证同一前缀同一天内严格递增；key 设 26 小时过期，
// 跨天后自然重置，不需要额外的清理任务。
@Service
public class BizNoServiceImpl implements BizNoService {

    private static final Logger log = LoggerFactory.getLogger(BizNoServiceImpl.class);

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    // 单号前缀
    private static final String PREFIX_ORDER = "ORD";
    private static final String PREFIX_REFUND = "RF";
    private static final String PREFIX_DIFF = "DIFF";
    private static final String PREFIX_EXPORT = "EXP";
    private static final String PREFIX_INVOICE = "INV";
    private static final String PREFIX_DUNNING = "DN";

    private final StringRedisTemplate redisTemplate;
    private final IdGenerator idGenerator;

    public BizNoServiceImpl(StringRedisTemplate redisTemplate, IdGenerator idGenerator) {
        this.redisTemplate = redisTemplate;
        this.idGenerator = idGenerator;
    }

    @Override
    public String nextOrderNo() {
        return next(PREFIX_ORDER);
    }

    @Override
    public String nextRefundNo() {
        return next(PREFIX_REFUND);
    }

    @Override
    public String nextDiffNo() {
        return next(PREFIX_DIFF);
    }

    @Override
    public String nextExportNo() {
        return next(PREFIX_EXPORT);
    }

    @Override
    public String nextInvoiceNo() {
        return next(PREFIX_INVOICE);
    }

    @Override
    public String nextDunningNo() {
        return next(PREFIX_DUNNING);
    }

    @Override
    public String next(String prefix) {
        String day = LocalDate.now().format(DAY);
        String key = "tc:billno:" + prefix + ":" + day;
        try {
            Long seq = redisTemplate.opsForValue().increment(key);
            if (seq != null && seq == 1L) {
                // 第一次创建当天计数器时设置过期，避免 key 永久堆积
                redisTemplate.expire(key, Duration.ofHours(26));
            }
            if (seq != null) {
                return String.format("%s-%s-%06d", prefix, day, seq);
            }
        } catch (Exception e) {
            // Redis 挂了不能挡住收钱：退化到雪花后缀，唯一性由 uk_order_no 兜底
            log.warn("单号 Redis 自增不可用，退化为雪花后缀：prefix={} err={}", prefix, e.getMessage());
        }
        long tail = Math.abs(idGenerator.nextId() % 1_000_000L);
        return String.format("%s-%s-%06d", prefix, day, tail);
    }
}
