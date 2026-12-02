package com.teamcollab.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

// Redis Pub/Sub 订阅者：把"别的实例广播出来的群聊消息"转给本实例持有的连接。
//
// 为什么需要它：WS 连接只存在于某一个实例上，而发出消息的 HTTP 请求可能落在另一个实例。
// 发消息 → outbox → MQ → ChatPushListener → Redis publish → 各实例订阅 → 各自写本地连接。
// 这条链路里 Redis 只做"跨实例通知"，不做消息存储（历史消息仍在 MySQL）。
@Component
public class ChatRedisSubscriber implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(ChatRedisSubscriber.class);

    // 与 ChatPushServiceImpl 的前缀保持一致
    private static final String CHANNEL_PREFIX = "tc:chat:ch:";

    private final WsSessionRegistry registry;

    public ChatRedisSubscriber(WsSessionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String channel = new String(message.getChannel(), StandardCharsets.UTF_8);
        if (!channel.startsWith(CHANNEL_PREFIX)) {
            return;
        }
        Long channelId;
        try {
            channelId = Long.valueOf(channel.substring(CHANNEL_PREFIX.length()));
        } catch (NumberFormatException e) {
            log.warn("群聊广播频道名不合法：{}", channel);
            return;
        }
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        // 原始 JSON 直接下发，前端按 type 字段分流（MESSAGE / RECALL）
        registry.broadcastToChannel(channelId, payload);
    }
}
