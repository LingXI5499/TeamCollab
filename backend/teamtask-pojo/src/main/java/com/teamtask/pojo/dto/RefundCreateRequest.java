package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RefundCreateRequest {
    @NotNull(message = "订单不能为空")
    private Long orderId;
    private String reason;
}
