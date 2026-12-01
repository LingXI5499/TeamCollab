package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

// 发送消息入参。
// clientMsgId 是弱网重发的幂等键：同一频道内重复提交只会产生一条消息。
@Data
public class MessageSendDTO {

    // TEXT / IMAGE / FILE
    private String msgType;

    @Size(max = 5000, message = "消息内容不能超过 5000 字")
    private String content;

    // msgType=FILE/IMAGE 时必填，指向 attachment
    private Long attachmentId;

    // 引用回复
    private Long replyToId;

    // @ 的成员 ID
    private List<Long> mentionIds;

    @NotBlank(message = "客户端消息 ID 不能为空")
    @Size(max = 64, message = "客户端消息 ID 不能超过 64 字符")
    private String clientMsgId;
}
