package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.MessageType;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("chat_message")
public class ChatMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long channelId;
    private Long senderId;
    private String content;
    private MessageType msgType;
    private Long fileId;
    private LocalDateTime createdAt;

    @TableField(exist = false)
    private String senderName;
    @TableField(exist = false)
    private String fileUrl;
}
