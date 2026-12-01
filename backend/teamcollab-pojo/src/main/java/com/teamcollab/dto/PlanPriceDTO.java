package com.teamcollab.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

// 改价入参。不覆盖历史：以当前版本为模板复制出一条 plan_version + 1 的新记录，
// 旧版本置为下架，已签合同的订单仍按自己的 plan_version 快照履约。
@Data
public class PlanPriceDTO {

    @NotNull(message = "月价不能为空")
    @DecimalMin(value = "0.00", message = "月价不能为负")
    private BigDecimal monthlyPrice;

    @NotNull(message = "年付折扣系数不能为空")
    @DecimalMin(value = "0.00", message = "年付折扣系数不能为负")
    private BigDecimal yearDiscount;

    @NotNull(message = "席位单价不能为空")
    @DecimalMin(value = "0.00", message = "席位单价不能为负")
    private BigDecimal seatPrice;

    // 新版本生效日期，为空表示立即生效
    private LocalDate effectiveFrom;
}
