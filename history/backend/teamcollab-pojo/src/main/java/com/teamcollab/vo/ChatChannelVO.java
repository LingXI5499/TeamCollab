package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 群聊频道出参，带未读数。
@Data
public class ChatChannelVO {

    private Long id;

    private Long projectId;

    private String channelCode;

    private String channelName;

    private String channelType;

    private String status;

    private LocalDateTime updateTime;

    // 未读数 = 游标之后、别人发的消息数
    private Integer unread;
}
