package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 工单回复入参。
// isInternal=true 表示客服内部备注，租户侧永远看不到。
@Data
public class TicketReplyDTO {

    @NotBlank(message = "回复内容不能为空")
    private String content;

    private Boolean isInternal;
}
