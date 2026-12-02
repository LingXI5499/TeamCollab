package com.teamcollab.service.chat.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.service.chat.ChatPushService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

// 群聊广播实现：发布到 Redis Pub/Sub。
// 为什么用 Pub/Sub 而不是直接把消息写到各实例：
//   实例之间没有直连，Pub/Sub 是唯一"一发多收"的轻量方案；
//   实例数超过 20 或跨机房时再换 Kafka（见 database/04-nosql.md §3.1 的换型条件）。
// 注意：Pub/Sub 不持久化，丢了靠客户端重连时用 afterId 补齐，不靠它保证不丢。
@Service
public class ChatPushServiceImpl implements ChatPushService {

    private static final Logger log = LoggerFactory.getLogger(ChatPushServiceImpl.class);

    // 频道前缀，与 docs/collaboration-design.md §2.3 一致
    private static final String CHANNEL_PREFIX = "tc:chat:ch:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ChatPushServiceImpl(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishMessage(Long tenantId, Long channelId, Long messageId, Long senderId, String msgType) {
        Map<String, Object> frame = new LinkedHashMap<>();
        frame.put("type", "MESSAGE");
        frame.put("tenantId", tenantId);
        frame.put("channelId", channelId);
        frame.put("messageId", messageId);
        frame.put("senderId", senderId);
        frame.put("msgType", msgType);
        publish(channelId, frame);
    }

    @Override
    public void publishRecall(Long tenantId, Long channelId, Long messageId) {
        Map<String, Object> frame = new LinkedHashMap<>();
        frame.put("type", "RECALL");
        frame.put("tenantId", tenantId);
        frame.put("channelId", channelId);
        frame.put("messageId", messageId);
        publish(channelId, frame);
    }

    private void publish(Long channelId, Map<String, Object> frame) {
        try {
            redisTemplate.convertAndSend(CHANNEL_PREFIX + channelId, objectMapper.writeValueAsString(frame));
        } catch (JsonProcessingException e) {
            // 序列化失败属于编码错误，抛出去让 MQ 重试并最终进死信，不要静默丢推送
            throw new IllegalStateException("群聊推送帧序列化失败", e);
        } catch (Exception e) {
            // Redis 不可用：抛出交给退避队列。消息已经落库，客户端重连后会补齐
            log.warn("群聊广播失败 channelId={} err={}", channelId, e.getMessage());
            throw new IllegalStateException("群聊广播失败", e);
        }
    }
}
