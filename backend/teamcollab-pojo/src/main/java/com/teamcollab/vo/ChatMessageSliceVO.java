package com.teamcollab.vo;

import lombok.Data;

import java.util.List;

// 消息切片。游标分页用 hasMore 告诉前端还要不要继续翻。
@Data
public class ChatMessageSliceVO {

    private List<ChatMessageVO> items;

    private Boolean hasMore;

    // 本批最大/最小 id，前端作为下次请求的游标
    private Long maxId;

    private Long minId;
}
