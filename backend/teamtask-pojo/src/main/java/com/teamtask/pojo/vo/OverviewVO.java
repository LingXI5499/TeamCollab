package com.teamtask.pojo.vo;

import com.teamtask.pojo.entity.TenantSubscription;
import lombok.Data;

import java.util.List;

@Data
public class OverviewVO {
    private long memberCount;
    private long projectCount;
    private long taskCount;
    private long myTaskCount;
    private long myDoneCount;
    private long myOverdueCount;
    private long todayDueCount;
    private TenantSubscription subscription;
    private List<ProjectStatsVO> projects;
    private List<MemberStatsVO> members;
}
