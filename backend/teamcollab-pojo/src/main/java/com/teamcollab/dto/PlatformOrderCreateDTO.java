package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 平台代租户下单入参：平台只指定租户，套餐、金额、席位和周期全部由服务端固定。
@Data
public class PlatformOrderCreateDTO {

    @NotNull(message = "请选择租户")
    private Long tenantId;

    // 可选幂等键：平台重复点击不会生成多张待支付单
    @Size(max = 96, message = "幂等键不能超过 96 字符")
    private String idempotencyKey;
}
