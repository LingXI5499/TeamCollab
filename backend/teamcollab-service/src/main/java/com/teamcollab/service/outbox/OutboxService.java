package com.teamcollab.service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.TenantContext;
import com.teamcollab.pojo.entity.OutboxEventEntity;
import com.teamcollab.utils.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 事件发布入口。
 * <p>
 * 业务代码<b>只调 {@link #append}</b>，与业务表在同一个事务里写 outbox 表；
 * <b>不注入 RabbitTemplate</b>，不直接发消息。这样"业务成功但消息没发"和
 * "消息发了但业务回滚"两种情况都不会发生。
 * <p>
 * 真正的投递由 {@code OutboxRelayJob} 调 {@link #relay} 完成。
 * <p>
 * 用法：
 * <pre>
 * &#64;Transactional
 * public void submit(Long taskId) {
 *     taskMapper.updateStatus(taskId, "SUBMITTED");
 *     outboxService.append("TASK", taskId.toString(), "TASK_SUBMITTED",
 *             "task.task.submitted", Map.of("taskId", taskId, "assigneeId", assigneeId));
 * }
 * </pre>
 */
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);

    /** 最大重试次数，超过置 DEAD */
    private static final int MAX_RETRY = 5;

    private final com.teamcollab.mapper.outbox.OutboxEventMapper mapper;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public OutboxService(com.teamcollab.mapper.outbox.OutboxEventMapper mapper,
                         IdGenerator idGenerator,
                         ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    /**
     * 追加一条待投递事件。<b>必须在调用方的事务里执行</b>。
     *
     * @param aggregateType 聚合类型 ORDER/TASK/TICKET/DOC/CHAT
     * @param aggregateId   聚合 ID，同一聚合的事件按它保序
     * @param eventType     事件类型，如 TASK_SUBMITTED
     * @param routingKey    路由键 {domain}.{aggregate}.{event}
     * @param payload       业务负载，不含二进制与大字段
     */
    public void append(String aggregateType, String aggregateId, String eventType,
                       String routingKey, Map<String, Object> payload) {
        OutboxEventEntity event = new OutboxEventEntity();
        event.setId(idGenerator.nextId());
        event.setEventId(nextEventId());
        event.setTenantId(TenantContext.get());
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setRoutingKey(routingKey);
        event.setPayload(toJson(payload));
        event.setStatus("PENDING");
        event.setRetryCount(0);
        event.setCreateTime(LocalDateTime.now());
        event.setUpdateTime(LocalDateTime.now());
        mapper.insert(event);
    }

    /** 构造 MQ 消息信封，字段与 database/04-nosql.md §3.3 一致 */
    public String envelope(OutboxEventEntity event) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", event.getEventId());
        envelope.put("eventType", event.getEventType());
        envelope.put("routingKey", event.getRoutingKey());
        envelope.put("tenantId", event.getTenantId());
        envelope.put("aggregateType", event.getAggregateType());
        envelope.put("aggregateId", event.getAggregateId());
        envelope.put("occurredAt", LocalDateTime.now().toString());
        envelope.put("version", 1);
        // payload 在库里是 JSON 文本，这里必须解析成对象再放进去。
        // 直接 put 字符串会变成双重编码：消费端拿到的是 "{\"a\":1}" 这样的字符串，
        // 读字段全部读不到（treeToValue 甚至会抛 no String-argument constructor）。
        envelope.put("payload", parsePayload(event.getPayload()));
        return toJson(envelope);
    }

    /** 把库里的 payload 文本还原成 JSON 节点；解析失败保留原字符串，便于人工排查 */
    private Object parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(payload);
        } catch (Exception e) {
            log.warn("outbox payload 不是合法 JSON，按字符串投递：{}", e.getMessage());
            return payload;
        }
    }

    /** 计算下一次重试时间：2, 4, 8, 16, 32 秒 */
    public LocalDateTime nextRetryAt(int retryCount) {
        long delaySeconds = (long) Math.pow(2, retryCount + 1);
        return LocalDateTime.now().plusSeconds(delaySeconds);
    }

    public int maxRetry() {
        return MAX_RETRY;
    }

    private String nextEventId() {
        // 雪花 ID 转字符串，既能排序又不暴露连续性
        return String.valueOf(idGenerator.nextId());
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            // payload 序列化失败属于编码错误，直接抛出让事务回滚，不要写入半成品事件
            throw new IllegalStateException("事件负载无法序列化", e);
        }
    }
}
