package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 群聊消息。对应 chat_message。
// 只追加：撤回是 is_deleted=1，不物理删除（审计可查）。
// (channel_id, client_msg_id) 唯一：弱网重发靠它去重。
@Data
@TableName("chat_message")
public class ChatMessageEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    // 冗余项目 ID，按项目检索时不必 join 频道
    private Long projectId;

    private Long channelId;

    private Long senderId;

    // TEXT / IMAGE / FILE / SYSTEM
    private String msgType;

    private String content;

    private Long attachmentId;

    private Long replyToId;

    // @ 的成员 ID 数组，JSON 字符串
    private String mentionJson;

    // 客户端生成的幂等键
    private String clientMsgId;

    private LocalDateTime createTime;

    private Integer isDeleted;
}
