package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目群聊频道。对应 chat_channel。
// 每个项目一个默认群（channel_code=group），可再建话题群。
// 群成员 = 项目成员，不单独建群成员表。
@Data
@TableName("chat_channel")
public class ChatChannelEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long projectId;

    // 项目内唯一，默认 group
    private String channelCode;

    private String channelName;

    // PROJECT 项目群 / TOPIC 话题群
    private String channelType;

    // ACTIVE / ARCHIVED
    private String status;

    private Long createdBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
