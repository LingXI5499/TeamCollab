package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 催收任务调整入参。
// 只允许两种动作：SKIPPED（本次先不催，必须写原因）、PENDING（恢复等待）。
// 不允许手工置 SENT/DONE——那会把真实发送状态弄脏。
@Data
public class DunningPatchDTO {

    @NotBlank(message = "目标状态不能为空")
    private String status;

    @NotBlank(message = "必须填写原因")
    @Size(max = 255, message = "原因不能超过 255 字符")
    private String note;
}
