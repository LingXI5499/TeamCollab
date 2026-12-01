package com.teamcollab.utils;

/**
 * 雪花 ID 生成器。
 * <p>
 * 为什么不用数据库自增：分库分表后自增会冲突；且自增 ID 暴露数据量。
 * 为什么不用 UUID：无序，作为 InnoDB 主键会导致页分裂，写入性能差。
 * <p>
 * 结构：1 位符号 + 41 位时间戳 + 5 位数据中心 + 5 位机器 + 12 位序列。
 * 单机每毫秒 4096 个，够用到本世纪。
 * <p>
 * <b>部署注意</b>：多实例部署时 {@code workerId} 必须互不相同，否则会生成重复 ID。
 * 由 {@code teamcollab.id.worker-id} 注入（K8s 下可用 StatefulSet 序号或 Pod IP 末位）。
 * <p>
 * <b>前端注意</b>：雪花 ID 超出 JS 的 2^53 安全整数，所有返回前端的 ID 必须转字符串，
 * 见 {@code LongToStringSerializer}。
 */
public class IdGenerator {

    /** 起始纪元：2024-01-01 00:00:00 UTC，比 1970 起算能多用 69 年 */
    private static final long EPOCH = 1704067200000L;

    private static final long WORKER_ID_BITS = 5L;
    private static final long DATACENTER_ID_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;

    private static final long MAX_WORKER_ID = ~(-1L << WORKER_ID_BITS);
    private static final long MAX_DATACENTER_ID = ~(-1L << DATACENTER_ID_BITS);
    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);

    private static final long WORKER_ID_SHIFT = SEQUENCE_BITS;
    private static final long DATACENTER_ID_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS + DATACENTER_ID_BITS;

    private final long workerId;
    private final long datacenterId;

    private long sequence = 0L;
    private long lastTimestamp = -1L;

    public IdGenerator(long workerId, long datacenterId) {
        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new IllegalArgumentException("workerId 必须在 0~" + MAX_WORKER_ID + " 之间");
        }
        if (datacenterId < 0 || datacenterId > MAX_DATACENTER_ID) {
            throw new IllegalArgumentException("datacenterId 必须在 0~" + MAX_DATACENTER_ID + " 之间");
        }
        this.workerId = workerId;
        this.datacenterId = datacenterId;
    }

    /**
     * 生成下一个 ID。synchronized 保证单实例内序列不冲突。
     * 若时钟回拨，等待追上而不是抛异常——短回拨（毫秒级）等得起，长时间回拨说明运维有问题。
     */
    public synchronized long nextId() {
        long timestamp = System.currentTimeMillis();

        if (timestamp < lastTimestamp) {
            long offset = lastTimestamp - timestamp;
            if (offset > 5000) {
                throw new IllegalStateException("时钟回拨超过 5 秒，拒绝生成 ID：" + offset + "ms");
            }
            timestamp = waitUntil(lastTimestamp);
        }

        if (timestamp == lastTimestamp) {
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0) {
                // 当前毫秒用尽，等下一毫秒
                timestamp = waitUntil(lastTimestamp + 1);
            }
        } else {
            sequence = 0L;
        }

        lastTimestamp = timestamp;

        return ((timestamp - EPOCH) << TIMESTAMP_SHIFT)
                | (datacenterId << DATACENTER_ID_SHIFT)
                | (workerId << WORKER_ID_SHIFT)
                | sequence;
    }

    /** 从 ID 反解时间戳，用于排查"这条数据是何时写的" */
    public static long timestampOf(long id) {
        return (id >> TIMESTAMP_SHIFT) + EPOCH;
    }

    private long waitUntil(long target) {
        long timestamp = System.currentTimeMillis();
        while (timestamp < target) {
            timestamp = System.currentTimeMillis();
        }
        return timestamp;
    }
}
