package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 阶段验收/驳回入参
@Data
public class PhaseAcceptDTO {

    // APPROVED / REJECTED
    @NotBlank(message = "验收结果不能为空")
    private String result;

    private String reason;
}
