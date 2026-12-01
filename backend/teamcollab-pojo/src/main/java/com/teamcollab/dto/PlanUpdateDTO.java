package com.teamcollab.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

// 修改套餐权益入参。只改权益（席位、项目上限、配额等），价格与版本号由系统控制。
@Data
public class PlanUpdateDTO {

    @NotBlank(message = "套餐名称不能为空")
    @Size(max = 64, message = "套餐名称不能超过 64 字符")
    private String planName;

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

    private String featureJson;

    // 1 上架 0 下架
    private Integer status;
}
