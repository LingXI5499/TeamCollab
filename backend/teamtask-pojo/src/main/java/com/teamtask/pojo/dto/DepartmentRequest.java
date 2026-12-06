package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DepartmentRequest {
    @NotBlank(message = "部门名称不能为空")
    private String name;
    private Long parentId;
    private Integer sort;
}
