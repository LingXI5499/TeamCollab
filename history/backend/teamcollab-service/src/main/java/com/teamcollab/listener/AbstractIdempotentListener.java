package com.teamcollab.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * MQ 消费基类：反序列化 + 幂等 + 手动 ack。
 * <p>
 * 子类只写 {@link #handle(String, JsonNode)}，不碰 ack、不碰幂等、不碰异常处理。
 * <p>
 * <b>三条纪律</b>（AGENTS.md 横切约定）：
 * <ol>
 *   <li>异常<b>不吞</b>：抛出去让消息进退避队列，吞掉会变成"消费成功但没处理"</li>
 *   <li>nack 且 {@code requeue=false}：让队列的 DLX 接手，避免死循环重投把消费者卡死</li>
 *   <li>先判幂等再执行业务：反过来会出现"业务已执行、Redis 标记失败"的重复</li>
 * </ol>
 */
public abstract class AbstractIdempotentListener implements ChannelAwareMessageListener {

    private static final Logger log = LoggerFactory.getLogger(AbstractIdempotentListener.class);

    /** 消费幂等键保留 7 天，覆盖 RabbitMQ 消息最长的滞留期 */
    private static final Duration CONSUMED_TTL = Duration.ofDays(7);

    private final com.teamcollab.service.common.IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    protected AbstractIdempotentListener(com.teamcollab.service.common.IdempotentService idempotentService,
                                         ObjectMapper objectMapper) {
        this.idempotentService = idempotentService;
        this.objectMapper = objectMapper;
    }

    /** 消费者名，用于隔离幂等键（不同消费组可以重复消费同一条事件） */
    protected abstract String consumerName();

    /** 真正的业务处理。抛异常即视为失败，消息会进退避队列 */
    protected abstract void handle(String eventId, JsonNode payload) throws Exception;

    @Override
    public void onMessage(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        String eventId = resolveEventId(message);

        try {
            if (eventId != null && !idempotentService.tryAcquire("mq:" + consumerName(), eventId, CONSUMED_TTL)) {
                // 重复投递：已经处理过，直接确认，不再执行业务
                channel.basicAck(deliveryTag, false);
                log.debug("[{}] 重复事件已跳过 eventId={}", consumerName(), eventId);
                return;
            }

            JsonNode envelope = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
            JsonNode payload = envelope.has("payload") ? envelope.get("payload") : envelope;
            handle(eventId, payload);

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("[{}] 消费失败 eventId={} 将进入退避队列", consumerName(), eventId, e);
            // 释放幂等键：否则重投时会被当成"已处理过"直接 ack，消息就真的丢了
            if (eventId != null) {
                idempotentService.release("mq:" + consumerName(), eventId);
            }
            // requeue=false：交给队列的 DLX / 退避队列，不在原地死循环
            channel.basicNack(deliveryTag, false, false);
        }
    }

    private String resolveEventId(Message message) {
        MessageProperties props = message.getMessageProperties();
        String messageId = props.getMessageId();
        if (messageId != null && !messageId.isBlank()) {
            return messageId;
        }
        Object header = props.getHeader("eventId");
        return header == null ? null : String.valueOf(header);
    }

    /**
     * 进程内投递入口（memory 模式用）。
     * <p>
     * 与 {@link #onMessage} 保持同一套语义：先判幂等再执行业务，失败释放幂等键并抛出，
     * 由调用方（OutboxRelayJob）把事件标记为待重试。
     * 差别只有 ack：内存模式没有 broker，自然也没有 deliveryTag。
     */
    public void deliver(String body) {
        String eventId = null;
        try {
            JsonNode envelope = objectMapper.readTree(body);
            eventId = envelope.hasNonNull("eventId") ? envelope.get("eventId").asText() : null;
            if (eventId != null
                    && !idempotentService.tryAcquire("mq:" + consumerName(), eventId, CONSUMED_TTL)) {
                log.debug("[{}] 重复事件已跳过 eventId={}", consumerName(), eventId);
                return;
            }
            JsonNode payload = envelope.has("payload") ? envelope.get("payload") : envelope;
            handle(eventId, payload);
        } catch (Exception e) {
            // 释放幂等键后再抛：否则重试时会被当成"已处理"直接跳过，事件就真的丢了
            if (eventId != null) {
                idempotentService.release("mq:" + consumerName(), eventId);
            }
            throw new IllegalStateException(
                    "[" + consumerName() + "] 本地投递处理失败 eventId=" + eventId, e);
        }
    }
}
