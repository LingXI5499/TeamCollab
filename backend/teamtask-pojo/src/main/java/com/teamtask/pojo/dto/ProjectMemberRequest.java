package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProjectMemberRequest {
    @NotNull(message = "成员不能为空")
    private Long userId;
    private String projectRole;
}
