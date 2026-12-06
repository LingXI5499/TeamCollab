package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PackageRequest {
    @NotBlank(message = "套餐编码不能为空")
    private String code;
    @NotBlank(message = "套餐名称不能为空")
    private String name;
    private BigDecimal priceMonth;
    private BigDecimal priceYear;
    private Integer seatLimit;
    private Integer projectLimit;
    private Integer storageLimitMb;
    private String description;
    private Integer status;
    private Integer sort;
}
