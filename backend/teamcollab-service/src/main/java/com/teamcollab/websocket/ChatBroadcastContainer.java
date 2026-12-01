package com.teamcollab.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

// 群聊广播订阅容器（带启动容错）。
//
// 为什么不能直接用 RedisMessageListenerContainer：
// 它的 start() 在 Redis 不可用时会抛异常，而它是 SmartLifecycle，
// 异常会直接把整个应用启动干挂——"Redis 抖一下，全站起不来"是不能接受的。
//
// 处理方式：
//   1) start() 失败只记 warn 并复位状态，让应用先起来
//   2) 由 ChatBroadcastRetryJob 每 30 秒重试，Redis 恢复后自动补订阅
// 代价是 Redis 宕机期间收不到跨实例推送（HTTP 发送仍然正常，历史消息也能拉）。
public class ChatBroadcastContainer extends RedisMessageListenerContainer {

    private static final Logger log = LoggerFactory.getLogger(ChatBroadcastContainer.class);

    public ChatBroadcastContainer(RedisConnectionFactory connectionFactory, ChatRedisSubscriber subscriber) {
        setConnectionFactory(connectionFactory);
        // 只订阅一个 pattern：每个频道建一个监听器会在频道多时把连接数拖爆
        addMessageListener(subscriber, new PatternTopic("tc:chat:ch:*"));
    }

    @Override
    public void start() {
        try {
            super.start();
            log.info("群聊广播订阅已启动");
        } catch (Exception e) {
            log.warn("群聊广播订阅启动失败（Redis 不可用？），30 秒后重试：{}", e.getMessage());
            // 必须复位：否则 isRunning 可能为 true，重试逻辑会以为已经订阅成功
            try {
                super.stop();
            } catch (Exception ignored) {
                // 停止失败无需处理，下一次 start 会重新尝试
            }
        }
    }
}
