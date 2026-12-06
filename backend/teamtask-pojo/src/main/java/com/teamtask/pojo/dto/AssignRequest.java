package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignRequest {
    @NotNull(message = "负责人不能为空")
    private Long assigneeId;
}
