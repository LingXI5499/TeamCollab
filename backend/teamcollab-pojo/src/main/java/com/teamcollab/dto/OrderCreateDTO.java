package com.teamcollab.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 下单入参。
// 注意这里没有金额字段：金额一律服务端按套餐快照重算，前端算出来的只作展示，
// 传上来也不采信——否则改个请求体就能一分钱买一年。
@Data
public class OrderCreateDTO {

    @NotBlank(message = "套餐编码不能为空")
    private String planCode;

    // 新购 / 续费 / 扩席
    @NotBlank(message = "订单类型不能为空")
    private String orderType;

    @NotNull(message = "账期月数不能为空")
    @Min(value = 1, message = "账期至少 1 个月")
    @Max(value = 36, message = "账期最长 36 个月")
    private Integer billingMonths;

    @NotNull(message = "席位数不能为空")
    @Min(value = 1, message = "席位至少 1 个")
    private Integer seatCount;

    // 券码，可选；抵扣金额由服务端算
    @Size(max = 32, message = "券码不能超过 32 字符")
    private String couponCode;

    @NotBlank(message = "支付渠道不能为空")
    private String channel;

    // 前端幂等键：双击提交只成一单
    @Size(max = 96, message = "幂等键不能超过 96 字符")
    private String idempotencyKey;

    // 1 自动续费
    private Integer autoRenew;
}
