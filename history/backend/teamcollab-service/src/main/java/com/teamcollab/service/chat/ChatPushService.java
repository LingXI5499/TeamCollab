package com.teamcollab.service.chat;

// 群聊推送服务（下行）。
// 群聊的发送走 REST 落库，WS 只负责把"已经落库的消息"推给订阅者：
//   1) 本实例上的连接由 websocket 包直接写回
//   2) 其它实例通过 Redis Pub/Sub 频道 tc:chat:ch:{channelId} 收到后再写给自己的连接
// 这里只做第 2 步——把消息广播出去，不关心谁在听。
public interface ChatPushService {

    // 广播一条已落库的消息到频道
    void publishMessage(Long tenantId, Long channelId, Long messageId, Long senderId, String msgType);

    // 广播撤回事件（只置 is_deleted，不删消息）
    void publishRecall(Long tenantId, Long channelId, Long messageId);
}
