package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DictTypeRequest {
    @NotBlank(message = "字典编码不能为空")
    private String code;
    @NotBlank(message = "字典名称不能为空")
    private String name;
}
