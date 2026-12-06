package com.teamtask.pojo.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class TaskUpdateRequest {
    private String title;
    private String description;
    private String priority;
    private Long assigneeId;
    private LocalDate startDate;
    private LocalDate dueDate;
    private List<Long> collaboratorIds;
}
