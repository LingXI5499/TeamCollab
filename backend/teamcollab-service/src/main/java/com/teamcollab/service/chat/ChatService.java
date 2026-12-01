package com.teamcollab.service.chat;

import com.teamcollab.dto.ChannelCreateDTO;
import com.teamcollab.dto.MessageSendDTO;
import com.teamcollab.vo.ChatChannelVO;
import com.teamcollab.vo.ChatMessageSliceVO;
import com.teamcollab.vo.ChatMessageVO;

import java.util.List;

// 群聊服务（上行 REST 落库，下行 WS 推送）。
// 为什么发送不走 WS：发送必须持久化 + 幂等 + 鉴权 + 写审计，这些是 HTTP 中间件的强项；
// WS 帧丢了没有重试语义。WS 只负责把"已经落库的消息"推给订阅者。
public interface ChatService {

    List<ChatChannelVO> channels(Long projectId);

    // 单个频道（含租户隔离校验）：WS 订阅前确认这个频道属于当前租户
    ChatChannelVO channel(Long channelId);

    ChatChannelVO createChannel(Long projectId, ChannelCreateDTO dto);

    // 项目没有默认群时自动建一个，保证任何项目都能直接发消息
    void ensureDefaultChannel(Long projectId);

    // 消息列表：beforeId 往前翻，afterId 断线补齐
    ChatMessageSliceVO messages(Long channelId, Long beforeId, Long afterId, int size);

    ChatMessageVO send(Long channelId, MessageSendDTO dto);

    // 撤回：只允许本人（项目负责人撤回需项目角色支撑，待线 2 补齐）
    void recall(Long channelId, Long messageId);

    // 上报已读游标
    void updateReadCursor(Long channelId, Long lastReadMessageId);
}
