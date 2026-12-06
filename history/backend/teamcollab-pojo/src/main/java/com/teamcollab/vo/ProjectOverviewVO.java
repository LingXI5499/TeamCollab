package com.teamcollab.vo;

import lombok.Data;

// 项目概览
@Data
public class ProjectOverviewVO {

    private Long projectId;
    private String projectName;
    private Integer progress;
    private Integer phaseTotal;
    private Integer phaseDone;
    private Integer taskTotal;
    private Integer taskDone;
    private Integer overdueCount;
    private Integer memberCount;
}
