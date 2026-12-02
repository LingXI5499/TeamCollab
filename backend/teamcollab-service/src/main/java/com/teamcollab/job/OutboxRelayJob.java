package com.teamcollab.job;

import com.teamcollab.mapper.outbox.OutboxEventMapper;
import com.teamcollab.mq.LocalEventBus;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.pojo.entity.OutboxEventEntity;
import com.teamcollab.properties.MqProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * outbox 投递器：把 {@code outbox_event} 里待投递的事件发到 RabbitMQ。
 * <p>
 * <b>这是全项目唯一允许发 MQ 的地方</b>（AGENTS.md 横切约定）。业务代码只写 outbox 表，
 * 不注入 {@link RabbitTemplate}。
 * <p>
 * 每 500ms 扫一批（200 条）。三个关键点：
 * <ol>
 *   <li>{@code FOR UPDATE SKIP LOCKED}：多实例并发不重复取（已实测，见 runtime-verification §3.1）</li>
 *   <li><b>publisher confirm</b>：broker 确认收到才置 SENT，否则按 2^n 退避重试</li>
 *   <li><b>MQ 不可用不丢事件</b>：发送异常只标记重试，事件仍在表里，恢复后自动补投</li>
 * </ol>
 * <p>
 * 事务说明：整批在一个事务里，锁的是 outbox 表的部分行，不影响业务表。
 * 批量小（200）是为了控制事务时长——锁太久会拖慢其他投递器实例。
 */
public class OutboxRelayJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayJob.class);

    /** 单批条数。太大则事务长、锁久；太小则频繁扫表 */
    private static final int BATCH_SIZE = 200;

    /** 等 confirm 的超时。超时按失败处理，宁可重投也不丢 */
    private static final long CONFIRM_TIMEOUT_SECONDS = 3L;

    /** SENT 记录保留天数 */
    private static final int SENT_RETENTION_DAYS = 7;

    private final OutboxEventMapper mapper;
    private final OutboxService outboxService;
    private final RabbitTemplate rabbitTemplate;
    private final MqProperties mqProperties;
    // memory 模式下才有这个 bean；rabbit 模式取到 null
    private final ObjectProvider<LocalEventBus> localEventBus;

    public OutboxRelayJob(OutboxEventMapper mapper,
                          OutboxService outboxService,
                          RabbitTemplate rabbitTemplate,
                          MqProperties mqProperties,
                          ObjectProvider<LocalEventBus> localEventBus) {
        this.mapper = mapper;
        this.outboxService = outboxService;
        this.rabbitTemplate = rabbitTemplate;
        this.mqProperties = mqProperties;
        this.localEventBus = localEventBus;
    }

    /**
     * 主循环。fixedDelay 而不是 fixedRate：上一轮没跑完就不会叠加，避免堆积。
     * initialDelay 5 秒：等应用完全起来再开始，避免启动瞬间连不上 MQ 刷一堆错误。
     */
    @Scheduled(fixedDelay = 500, initialDelay = 5000)
    public void relay() {
        try {
            int handled = relayOnce();
            if (handled > 0) {
                log.debug("outbox 投递完成 {} 条", handled);
            }
        } catch (Exception e) {
            // 不能让异常跳出调度方法，否则调度线程会停掉整个任务
            log.error("outbox 投递失败", e);
        }
    }

    /**
     * 执行一轮投递，返回处理条数。
     * <p>
     * 独立成公开方法是为了让集成测试能手动触发一次，不必等调度。
     */
    @Transactional(rollbackFor = Exception.class)
    public int relayOnce() {
        LocalDateTime now = LocalDateTime.now();
        List<OutboxEventEntity> events = mapper.selectPendingForUpdate(now, BATCH_SIZE);
        if (events.isEmpty()) {
            return 0;
        }

        int sent = 0;
        for (OutboxEventEntity event : events) {
            if (publish(event)) {
                mapper.markSent(event.getId(), LocalDateTime.now());
                sent++;
            } else {
                int nextRetry = (event.getRetryCount() == null ? 0 : event.getRetryCount()) + 1;
                // markRetry 内部在 retryCount >= 5 时转 DEAD
                mapper.markRetry(event.getId(), nextRetry, outboxService.nextRetryAt(nextRetry));
                if (nextRetry >= outboxService.maxRetry()) {
                    log.error("事件重试耗尽转 DEAD：eventId={} type={}", event.getEventId(), event.getEventType());
                }
            }
        }
        return sent;
    }

    /**
     * 发一条并等 broker 确认。
     *
     * @return true 表示 broker 已确认
     */
    private boolean publish(OutboxEventEntity event) {
        try {
            String body = outboxService.envelope(event);

            // memory 模式：直接交给进程内总线，不经过 AMQP。
            // 仍然沿用 outbox 表做状态机（PENDING→SENT/重试），所以业务侧完全无感。
            LocalEventBus bus = localEventBus.getIfAvailable();
            if (bus != null && "memory".equalsIgnoreCase(mqProperties.getMode())) {
                try {
                    bus.dispatch(event.getRoutingKey(), body);
                    return true;
                } catch (Exception e) {
                    log.warn("本地投递失败 eventId={} routingKey={} err={}",
                            event.getEventId(), event.getRoutingKey(), e.getMessage());
                    return false;
                }
            }

            CorrelationData correlation = new CorrelationData(event.getEventId());

            rabbitTemplate.convertAndSend(
                    mqProperties.getExchange(),
                    event.getRoutingKey(),
                    body.getBytes(StandardCharsets.UTF_8),
                    message -> {
                        message.getMessageProperties().setContentType("application/json");
                        message.getMessageProperties().setContentEncoding(StandardCharsets.UTF_8.name());
                        message.getMessageProperties().setMessageId(event.getEventId());
                        message.getMessageProperties().setHeader("tenantId", event.getTenantId());
                        message.getMessageProperties().setHeader("aggregateType", event.getAggregateType());
                        message.getMessageProperties().setHeader("aggregateId", event.getAggregateId());
                        return message;
                    },
                    correlation);

            CorrelationData.Confirm confirm =
                    correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!confirm.isAck()) {
                log.warn("MQ 未确认 eventId={} reason={}", event.getEventId(), confirm.getReason());
                return false;
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            // MQ 不可用：只记日志，事件留在表里，恢复后自动补投
            log.warn("投递异常 eventId={} routingKey={} err={}",
                    event.getEventId(), event.getRoutingKey(), e.getMessage());
            return false;
        }
    }

    /**
     * 每天凌晨清理 7 天前已投递的记录，避免表无限增长。
     * 只删 SENT，DEAD 留着等人工处理。
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void cleanupSent() {
        LocalDateTime before = LocalDateTime.now().minusDays(SENT_RETENTION_DAYS);
        int deleted = mapper.deleteSentBefore(before);
        if (deleted > 0) {
            log.info("清理已投递事件 {} 条（早于 {}）", deleted, before);
        }
    }
}
