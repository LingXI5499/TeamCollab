package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DictItemRequest {
    @NotNull(message = "字典类型不能为空")
    private Long typeId;
    private String label;
    private String value;
    private Integer sort;
    private Integer status;
}
