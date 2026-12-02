package com.teamcollab.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.teamcollab.service.chat.ChatPushService;
import com.teamcollab.service.common.IdempotentService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

// 群聊推送消费者：绑定 chat.message.created（单活消费者，保证推送顺序）。
// 消息落库与 outbox 写入都在发送接口里完成，这里只负责"推给各实例"。
@Component
public class ChatPushListener extends AbstractIdempotentListener {

    private final ChatPushService chatPushService;

    public ChatPushListener(IdempotentService idempotentService,
                            ObjectMapper objectMapper,
                            ChatPushService chatPushService) {
        super(idempotentService, objectMapper);
        this.chatPushService = chatPushService;
    }

    // 注解必须落在方法上；类级 @RabbitListener 配 ChannelAwareMessageListener 不会注册处理器
    @Override
    @RabbitListener(queues = "${teamcollab.mq.queues.chat-push:q.chat.push}")
    public void onMessage(Message message, Channel channel) throws IOException {
        super.onMessage(message, channel);
    }

    @Override
    protected String consumerName() {
        return "chat-push";
    }

    @Override
    protected void handle(String eventId, JsonNode payload) {
        // payload 约定：{tenantId, channelId, messageId, senderId, msgType, action}
        Long channelId = longValue(payload, "channelId");
        Long messageId = longValue(payload, "messageId");
        if (channelId == null || messageId == null) {
            // 缺关键字段属于生产端错误，抛出去进死信，便于发现
            throw new IllegalArgumentException("群聊推送事件缺少 channelId/messageId，eventId=" + eventId);
        }
        Long tenantId = longValue(payload, "tenantId");
        String action = payload.hasNonNull("action") ? payload.get("action").asText() : "MESSAGE";

        if ("RECALL".equalsIgnoreCase(action)) {
            chatPushService.publishRecall(tenantId, channelId, messageId);
            return;
        }
        chatPushService.publishMessage(tenantId, channelId, messageId,
                longValue(payload, "senderId"),
                payload.hasNonNull("msgType") ? payload.get("msgType").asText() : "TEXT");
    }

    private Long longValue(JsonNode payload, String field) {
        if (!payload.hasNonNull(field)) {
            return null;
        }
        JsonNode node = payload.get(field);
        // ID 可能以字符串形式出现在事件里（雪花 ID 超过 JS 安全整数），两种都要兼容
        return node.isTextual() ? Long.valueOf(node.asText()) : node.asLong();
    }
}
