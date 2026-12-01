package com.teamcollab.mq;

import com.teamcollab.listener.AbstractIdempotentListener;
import com.teamcollab.listener.ChatPushListener;
import com.teamcollab.listener.ExportRunListener;
import com.teamcollab.listener.NotifyListener;
import com.teamcollab.listener.SearchSyncListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.PatternMatchUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 进程内事件总线（teamcollab.mq.mode=memory 时启用）。
 *
 * 为什么需要它：本机没有 RabbitMQ 时，outbox 里的事件永远投不出去，
 * 群聊推送、站内信、导出全部停在"已写入 outbox"这一步，功能看起来像坏的。
 * 这个总线让同一条链路在没有 broker 的机器上也能跑通，代价只是丢掉 broker 的持久化与 prefetch。
 *
 * 路由表与 {@link com.teamcollab.config.RabbitConfig} 的 Binding 一一对应——
 * 改绑定关系时两边都要改，这是一处有意的重复：让"有没有 MQ"不影响业务链路的走向。
 */
@Component
@ConditionalOnProperty(name = "teamcollab.mq.mode", havingValue = "memory")
public class LocalEventBus {

    private static final Logger log = LoggerFactory.getLogger(LocalEventBus.class);

    /** routing key 模式 → 消费者列表（同一模式可能有多个消费者，与 MQ 的 fanout 语义一致） */
    private final Map<String, List<AbstractIdempotentListener>> routes = new LinkedHashMap<>();

    public LocalEventBus(NotifyListener notifyListener,
                         ChatPushListener chatPushListener,
                         SearchSyncListener searchSyncListener,
                         ExportRunListener exportRunListener) {
        // 与 RabbitConfig 的 Binding 对齐：
        //   q.notify       ← *.notification.*
        //   q.search.sync  ← task.*.* / doc.*.*
        //   q.chat.push    ← chat.message.created
        //   q.export.run   ← export.requested
        register("*.notification.*", notifyListener);
        register("task.*.*", searchSyncListener);
        register("doc.*.*", searchSyncListener);
        register("chat.message.created", chatPushListener);
        register("export.requested", exportRunListener);
        log.info("MQ 运行在 memory 模式：outbox 事件将由进程内总线直接分发给消费者");
    }

    private void register(String pattern, AbstractIdempotentListener listener) {
        routes.computeIfAbsent(pattern, k -> new ArrayList<>()).add(listener);
    }

    /**
     * 分发一条事件。
     * <p>
     * 一个 key 命中的消费者全部执行；任一失败就整体抛出，
     * 由 OutboxRelayJob 把事件标记为待重试（与 MQ 下"消费失败进退避队列"的语义一致）。
     */
    public void dispatch(String routingKey, String body) {
        List<AbstractIdempotentListener> matched = new ArrayList<>();
        routes.forEach((pattern, listeners) -> {
            if (PatternMatchUtils.simpleMatch(pattern, routingKey)) {
                matched.addAll(listeners);
            }
        });
        if (matched.isEmpty()) {
            // 没有消费者不是错误：与 topic exchange 上"没有绑定"同义
            log.debug("本地总线无消费者 routingKey={}", routingKey);
            return;
        }

        IllegalStateException failure = null;
        for (AbstractIdempotentListener listener : matched) {
            try {
                listener.deliver(body);
            } catch (IllegalStateException e) {
                // 继续投给其它消费者：一个消费者失败不该让同一条事件的其他处理也丢掉
                // 这里必须把堆栈打出来——只记 message 会让排查变成猜谜
                log.error("本地投递消费者失败 routingKey={} 原因：{}", routingKey, e.getCause() == null
                        ? e.getMessage() : e.getCause().getMessage(), e);
                failure = e;
            }
        }
        if (failure != null) {
            throw failure;
        }
    }
}
