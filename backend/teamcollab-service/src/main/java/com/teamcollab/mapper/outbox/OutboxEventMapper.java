package com.teamcollab.mapper.outbox;

import com.teamcollab.pojo.entity.OutboxEventEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * outbox 事件的数据访问。
 * <p>
 * <b>SQL 全部写在 XML</b>（AGENTS.md 1.5）：接口只声明方法签名，不写 {@code @Select} 注解。
 * <p>
 * 注意本表在 {@code ignore-tables} 里，不走自动租户隔离——投递器要跨租户扫表。
 */
public interface OutboxEventMapper {

    /**
     * 取一批待投递事件。
     * <p>
     * {@code FOR UPDATE SKIP LOCKED} 是多实例安全的关键：后到的实例跳过已被锁住的行，
     * 而不是等锁。实测三个实例并发取 10 条，分别拿到 4/4/2 条且不重不漏
     * （见 docs/runtime-verification.md §3.1）。
     *
     * @param now   当前时间，用来判断 next_retry_at 是否到期
     * @param limit 批量大小
     */
    List<OutboxEventEntity> selectPendingForUpdate(@Param("now") LocalDateTime now,
                                                   @Param("limit") int limit);

    int markSent(@Param("id") Long id, @Param("sentAt") LocalDateTime sentAt);

    int markRetry(@Param("id") Long id,
                  @Param("retryCount") int retryCount,
                  @Param("nextRetryAt") LocalDateTime nextRetryAt);

    int markDead(@Param("id") Long id);

    /** 清理 N 天前已投递的记录，避免表无限增长 */
    int deleteSentBefore(@Param("before") LocalDateTime before);

    /** 兜底：投递器崩溃时可能遗留"一直 PENDING"的事件 */
    int resetStalePending(@Param("before") LocalDateTime before,
                          @Param("now") LocalDateTime now);

    int insert(OutboxEventEntity event);
}
