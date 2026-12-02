package com.teamcollab.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

// 关闭工单入参，带满意度（1–5），为空表示客户未评价。
@Data
public class TicketCloseDTO {

    @Min(value = 1, message = "满意度最低 1 分")
    @Max(value = 5, message = "满意度最高 5 分")
    private Integer csat;

    private String remark;
}
