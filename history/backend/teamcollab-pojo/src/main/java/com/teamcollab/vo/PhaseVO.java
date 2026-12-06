package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 项目阶段
@Data
public class PhaseVO {

    private Long id;
    private Long projectId;
    private String phaseName;
    private Integer sortNo;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private Long ownerMemberId;
    private String ownerName;
    private String acceptStatus;
    private Long retroProjectDocId;
    private Long acceptedBy;
    private LocalDateTime acceptedAt;
    private Integer taskTotal;
    private Integer taskDone;
}
