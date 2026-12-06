package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class TaskCreateRequest {
    @NotNull(message = "项目不能为空")
    private Long projectId;
    @NotBlank(message = "任务标题不能为空")
    private String title;
    private String description;
    private String priority;
    private Long assigneeId;
    private LocalDate startDate;
    private LocalDate dueDate;
    private List<Long> collaboratorIds;
}
