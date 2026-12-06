package com.teamtask.pojo.dto;

import com.teamtask.common.enums.BillingCycle;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OrderCreateRequest {
    @NotNull(message = "套餐不能为空")
    private Long packageId;
    @NotNull(message = "计费周期不能为空")
    private BillingCycle billingCycle;
}
