package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 计划条目：任务与周/日计划的关联，对应 plan_item
@Data
@TableName("plan_item")
public class PlanItemEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private String planLevel;
    private Long planId;
    private Long taskId;
    private Long memberId;
    private BigDecimal plannedHours;
    private BigDecimal actualHours;
    private Integer sortNo;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
