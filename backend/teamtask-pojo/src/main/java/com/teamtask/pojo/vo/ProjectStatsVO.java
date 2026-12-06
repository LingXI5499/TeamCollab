package com.teamtask.pojo.vo;

import lombok.Data;

@Data
public class ProjectStatsVO {
    private Long projectId;
    private String projectName;
    private String status;
    private long total;
    private long done;
    private long inProgress;
    private long overdue;
    private long notStarted;
    private int progress;
}
