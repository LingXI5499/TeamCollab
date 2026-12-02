package com.teamcollab.job;

import com.teamcollab.websocket.ChatBroadcastContainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 群聊广播订阅的自愈任务。
//
// 背景：ChatBroadcastContainer 启动时如果 Redis 不可用，只记 warn 不抛异常，
// 应用能起来但收不到跨实例推送。这个任务每 30 秒检查一次，没在跑就再拉起来，
// Redis 恢复后订阅自动补上，不需要重启应用。
@Component
public class ChatBroadcastRetryJob {

    private static final Logger log = LoggerFactory.getLogger(ChatBroadcastRetryJob.class);

    private final ChatBroadcastContainer container;

    public ChatBroadcastRetryJob(ChatBroadcastContainer container) {
        this.container = container;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void ensureSubscribed() {
        if (container.isRunning()) {
            return;
        }
        // 未运行说明之前启动失败（Redis 掉线或还没起来），重试一次
        log.info("检测到群聊广播订阅未运行，尝试重新订阅");
        container.start();
    }
}
