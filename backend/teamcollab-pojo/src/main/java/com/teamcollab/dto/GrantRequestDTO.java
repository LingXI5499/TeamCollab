package com.teamcollab.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

// 申请业务只读授权入参。
// scope 只允许 *:view 类权限；hours 上限 24，超过直接 409。
@Data
public class GrantRequestDTO {

    // 关联工单，可为空（例如电话报障后直接申请）
    private Long ticketId;

    @NotEmpty(message = "授权范围不能为空")
    private List<String> scope;

    @NotBlank(message = "授权原因不能为空")
    private String reason;

    @Min(value = 1, message = "授权窗口至少 1 小时")
    @Max(value = 24, message = "授权窗口不得超过 24 小时")
    private Integer hours;
}
