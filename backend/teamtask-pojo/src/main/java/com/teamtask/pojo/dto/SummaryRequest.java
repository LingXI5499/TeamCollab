package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SummaryRequest {
    @NotBlank(message = "标题不能为空")
    private String title;
    private String content;
}
