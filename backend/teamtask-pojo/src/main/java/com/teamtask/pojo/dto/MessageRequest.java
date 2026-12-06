package com.teamtask.pojo.dto;

import com.teamtask.common.enums.MessageType;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MessageRequest {
    @NotBlank(message = "消息内容不能为空")
    private String content;
    private MessageType msgType = MessageType.TEXT;
    private Long fileId;
}
