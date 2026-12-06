package com.teamcollab.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

// 下单入参。MVP 只有一个套餐，前端不再选择套餐/账期/席位；
// 保留下单幂等键即可，其余金额必须由服务端固定重算。
@Data
public class OrderCreateDTO {

    private String planCode;

    private String orderType;

    private Integer billingMonths;

    private Integer seatCount;

    private String couponCode;

    private String channel;

    // 前端幂等键：双击提交只成一单
    @Size(max = 96, message = "幂等键不能超过 96 字符")
    private String idempotencyKey;

    private Integer autoRenew;
}
