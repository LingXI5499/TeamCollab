package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;

// 逾期任务
@Data
public class OverdueTaskVO {

    private Long taskId;
    private String taskNo;
    private String taskTitle;
    private Long projectId;
    private String projectName;
    private Long assigneeId;
    private String assigneeName;
    private LocalDate dueDate;
    private Long overdueDays;
    private String status;
}
