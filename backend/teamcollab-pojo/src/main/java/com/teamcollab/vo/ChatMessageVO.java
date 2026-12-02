package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 群聊消息出参。
// isDeleted=1 时前端渲染"已撤回"占位，不删除本地记录——顺序不能乱。
@Data
public class ChatMessageVO {

    private Long id;

    private Long channelId;

    private Long senderId;

    private String msgType;

    private String content;

    private Long attachmentId;

    private Long replyToId;

    private String mentionJson;

    private String clientMsgId;

    private Integer isDeleted;

    private LocalDateTime createTime;
}
