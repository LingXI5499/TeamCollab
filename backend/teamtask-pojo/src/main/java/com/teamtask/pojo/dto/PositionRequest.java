package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PositionRequest {
    @NotBlank(message = "岗位名称不能为空")
    private String name;
    private Integer sort;
}
