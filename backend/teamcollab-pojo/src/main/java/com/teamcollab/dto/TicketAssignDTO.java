package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 工单分派入参（平台客服台）。
@Data
public class TicketAssignDTO {

    @NotNull(message = "被分派客服不能为空")
    private Long assigneeId;
}
