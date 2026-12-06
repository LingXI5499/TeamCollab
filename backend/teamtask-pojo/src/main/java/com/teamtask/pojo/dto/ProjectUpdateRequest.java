package com.teamtask.pojo.dto;

import com.teamtask.common.enums.ProjectStatus;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ProjectUpdateRequest {
    private String name;
    private String description;
    private String projectType;
    private ProjectStatus status;
    private Long ownerId;
    private LocalDate startDate;
    private LocalDate endDate;
}
