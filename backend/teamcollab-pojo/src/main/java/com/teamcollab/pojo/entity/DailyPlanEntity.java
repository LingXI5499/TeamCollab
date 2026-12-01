package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 日计划，对应 daily_plan
@Data
@TableName("daily_plan")
public class DailyPlanEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long weekPlanId;
    private Long memberId;
    private LocalDate planDate;
    private String content;
    private String report;
    private BigDecimal plannedHours;
    private BigDecimal actualHours;
    private String status;
    @Version
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer isDeleted;
}
