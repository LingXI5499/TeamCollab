package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

// 工作台：本周计划为主线 + 今日安排 + 待验收 + 逾期
@Data
public class WorkbenchVO {

    private LocalDate weekStart;
    private LocalDate today;
    private DailyPlanVO todayPlan;
    private List<WeekPlanVO> weekPlans;
    private List<TaskVO> pendingVerifications;
    private List<TaskVO> overdueTasks;
    private Integer weekTaskTotal;
    private Integer weekTaskDone;
}
