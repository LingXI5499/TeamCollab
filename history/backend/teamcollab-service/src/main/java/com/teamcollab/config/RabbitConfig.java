package com.teamcollab.config;

import com.teamcollab.properties.MqProperties;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MQ 拓扑声明。名称与 database/04-nosql.md §3.2 一一对应。
 *
 * <pre>
 *                       ┌──────────────┐
 *   outbox 投递 ───────> │ tc.biz       │ topic
 *                       └──────┬───────┘
 *         ┌────────────┬───────┴────┬────────────┬──────────────┐
 *    q.notify   q.search.sync  q.audit.archive  q.chat.push  q.export.run
 * </pre>
 * <p>
 * <b>为什么用 topic 而不是 direct</b>：一个事件要能被多个消费组各自收到（任务提交要同时
 * 通知人、更新 ES、写审计），topic 的通配符绑定比 direct 少维护很多 binding。
 * <p>
 * <b>队列用 durable + 不自动删除</b>：消费者临时下线时消息要留着，不能因为没人消费就删队列。
 */
@Configuration
@EnableRabbit
public class RabbitConfig {

    // ==================== Exchange ====================

    @Bean
    public TopicExchange bizExchange(MqProperties props) {
        return new TopicExchange(props.getExchange(), true, false);
    }

    /** 退避重试 exchange：TTL 到期后经 DLX 回到业务 exchange */
    @Bean
    public DirectExchange retryExchange(MqProperties props) {
        return new DirectExchange(props.getRetryExchange(), true, false);
    }

    /** 死信 exchange：3 轮重试仍失败的消息落这里，等人工处理 */
    @Bean
    public TopicExchange dlqExchange(MqProperties props) {
        return new TopicExchange(props.getDlqExchange(), true, false);
    }

    // ==================== Queue ====================

    /** 通知：站内信 + 邮件 + 短信 */
    @Bean
    public Queue notifyQueue(MqProperties props) {
        return QueueBuilder.durable(props.queue("notify"))
                .deadLetterExchange(props.getDlqExchange())
                .deadLetterRoutingKey(props.queue("notify") + ".dlq")
                .build();
    }

    /** ES 索引同步 */
    @Bean
    public Queue searchSyncQueue(MqProperties props) {
        return QueueBuilder.durable(props.queue("search-sync"))
                .deadLetterExchange(props.getDlqExchange())
                .deadLetterRoutingKey(props.queue("search-sync") + ".dlq")
                .build();
    }

    /** 审计归档到 Mongo */
    @Bean
    public Queue auditArchiveQueue(MqProperties props) {
        return QueueBuilder.durable(props.queue("audit-archive"))
                .deadLetterExchange(props.getDlqExchange())
                .deadLetterRoutingKey(props.queue("audit-archive") + ".dlq")
                .build();
    }

    /**
     * 群聊推送。
     * <p>
     * {@code x-single-active-consumer=true}：同一时刻只有一个消费者在消费，
     * 保证消息按 id 顺序送到 Pub/Sub。群聊本身不要求严格顺序（客户端按 id 排序），
     * 这里开它是因为推送顺序乱会导致"先看到回复再看到原消息"的体验问题。
     */
    @Bean
    public Queue chatPushQueue(MqProperties props) {
        return QueueBuilder.durable(props.queue("chat-push"))
                .withArgument("x-single-active-consumer", true)
                .deadLetterExchange(props.getDlqExchange())
                .deadLetterRoutingKey(props.queue("chat-push") + ".dlq")
                .build();
    }

    /** 导出任务执行 */
    @Bean
    public Queue exportRunQueue(MqProperties props) {
        return QueueBuilder.durable(props.queue("export-run"))
                .deadLetterExchange(props.getDlqExchange())
                .deadLetterRoutingKey(props.queue("export-run") + ".dlq")
                .build();
    }

    // ==================== Binding（routing key 规则：{domain}.{aggregate}.{event}） ====================

    @Bean
    public Binding notifyBinding(Queue notifyQueue, TopicExchange bizExchange) {
        return BindingBuilder.bind(notifyQueue).to(bizExchange).with("*.notification.*");
    }

    @Bean
    public Binding searchSyncTaskBinding(Queue searchSyncQueue, TopicExchange bizExchange) {
        return BindingBuilder.bind(searchSyncQueue).to(bizExchange).with("task.*.*");
    }

    @Bean
    public Binding searchSyncDocBinding(Queue searchSyncQueue, TopicExchange bizExchange) {
        return BindingBuilder.bind(searchSyncQueue).to(bizExchange).with("doc.*.*");
    }

    @Bean
    public Binding auditArchiveBinding(Queue auditArchiveQueue, TopicExchange bizExchange) {
        return BindingBuilder.bind(auditArchiveQueue).to(bizExchange).with("audit.*.*");
    }

    @Bean
    public Binding chatPushBinding(Queue chatPushQueue, TopicExchange bizExchange) {
        return BindingBuilder.bind(chatPushQueue).to(bizExchange).with("chat.message.created");
    }

    @Bean
    public Binding exportRunBinding(Queue exportRunQueue, TopicExchange bizExchange) {
        return BindingBuilder.bind(exportRunQueue).to(bizExchange).with("export.requested");
    }
}
