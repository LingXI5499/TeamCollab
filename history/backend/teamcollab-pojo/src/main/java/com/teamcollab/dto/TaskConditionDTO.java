package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 任务完成条件入参
@Data
public class TaskConditionDTO {

    @NotBlank(message = "完成条件内容不能为空")
    @Size(max = 255, message = "完成条件不能超过 255 字")
    private String content;

    // 默认必选
    private Boolean required;
}
