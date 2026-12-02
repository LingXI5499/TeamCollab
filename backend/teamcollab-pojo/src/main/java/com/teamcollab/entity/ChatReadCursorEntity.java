package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 已读游标。对应 chat_read_cursor。
// 只记"读到哪条"，未读数实时 COUNT(id > cursor) 算，不存冗余计数。
@Data
@TableName("chat_read_cursor")
public class ChatReadCursorEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long channelId;

    private Long memberId;

    private Long lastReadMessageId;

    private LocalDateTime lastReadAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
