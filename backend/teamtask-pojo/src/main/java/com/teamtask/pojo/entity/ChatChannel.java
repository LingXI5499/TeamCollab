package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.ChannelType;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("chat_channel")
public class ChatChannel {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long projectId;
    private ChannelType type;
    private String name;
    private LocalDateTime createdAt;

    @TableField(exist = false)
    private String lastMessage;
    @TableField(exist = false)
    private LocalDateTime lastMessageAt;
    @TableField(exist = false)
    private Long unreadCount;
}
