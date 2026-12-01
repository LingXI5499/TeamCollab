package com.teamcollab.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MQ 拓扑名称。队列名与 routing key 规则见 database/04-nosql.md §3.2。
 *
 * <pre>
 * teamcollab:
 *   mq:
 *     exchange: tc.biz
 *     retry-exchange: tc.retry
 *     dlq-exchange: tc.dlq
 *     queues:
 *       notify: q.notify
 *       chat-push: q.chat.push
 * </pre>
 * <p>
 * 抽成配置而不是硬编码：不同环境（dev/test）可以共用一套 RabbitMQ 但用不同前缀，
 * 避免测试环境的消息打到生产队列里。
 */
@ConfigurationProperties(prefix = "teamcollab.mq")
public class MqProperties {

    /** 业务事件主 exchange（topic） */
    private String exchange = "tc.biz";

    /** 退避重试 exchange */
    private String retryExchange = "tc.retry";

    /** 死信 exchange */
    private String dlqExchange = "tc.dlq";

    /** 队列名映射：逻辑名 → 实际队列名 */
    private Map<String, String> queues = new LinkedHashMap<>();

    public String getExchange() {
        return exchange;
    }

    public void setExchange(String exchange) {
        this.exchange = exchange;
    }

    public String getRetryExchange() {
        return retryExchange;
    }

    public void setRetryExchange(String retryExchange) {
        this.retryExchange = retryExchange;
    }

    public String getDlqExchange() {
        return dlqExchange;
    }

    public void setDlqExchange(String dlqExchange) {
        this.dlqExchange = dlqExchange;
    }

    public Map<String, String> getQueues() {
        return queues;
    }

    public void setQueues(Map<String, String> queues) {
        this.queues = queues;
    }

    /** 取队列名，取不到时回退到逻辑名，避免 NPE */
    public String queue(String logicalName) {
        return queues.getOrDefault(logicalName, logicalName);
    }
}
