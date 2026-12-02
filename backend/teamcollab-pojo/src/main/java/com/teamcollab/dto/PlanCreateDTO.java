package com.teamcollab.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

// 新建套餐入参。套餐一旦有订单引用就不再改价，改价走"新增版本"（PlanPriceDTO）。
@Data
public class PlanCreateDTO {

    @NotBlank(message = "套餐编码不能为空")
    @Size(max = 32, message = "套餐编码不能超过 32 字符")
    private String planCode;

    @NotBlank(message = "套餐名称不能为空")
    @Size(max = 64, message = "套餐名称不能超过 64 字符")
    private String planName;

    @NotNull(message = "月价不能为空")
    @DecimalMin(value = "0.00", message = "月价不能为负")
    private BigDecimal monthlyPrice;

    // 年付折扣系数，1.00 表示不打折
    @DecimalMin(value = "0.00", message = "年付折扣系数不能为负")
    private BigDecimal yearDiscount;

    @Min(value = 1, message = "包含席位数至少 1")
    private Integer seatLimit;

    @DecimalMin(value = "0.00", message = "席位单价不能为负")
    private BigDecimal seatPrice;

    private Integer projectLimit;

    private Integer auditDays;

    private Integer customRoleLimit;

    private Integer storageGb;

    private Integer apiLimit;

    private Integer trialDays;

    // 功能开关，直接存 JSON 字符串，结构由运营侧约定
    private String featureJson;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;
}
