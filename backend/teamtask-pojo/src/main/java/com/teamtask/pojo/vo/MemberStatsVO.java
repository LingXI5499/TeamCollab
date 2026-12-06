package com.teamtask.pojo.vo;

import lombok.Data;

@Data
public class MemberStatsVO {
    private Long userId;
    private String userName;
    private String departmentName;
    private String positionName;
    private long total;
    private long done;
    private long inProgress;
    private long overdue;
    private long projectCount;
}
