package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 授权审批入参（租户 OWNER/ADMIN）。
@Data
public class GrantApproveDTO {

    @NotNull(message = "审批结论不能为空")
    private Boolean approved;

    private String comment;
}
