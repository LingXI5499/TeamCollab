package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 套餐。对应 database/01-schema.sql 的 package_plan。
// 同一 plan_code 可以有多条 plan_version 记录：改价不动历史，只新增版本，
// 订单与订阅快照都存 plan_version，事后能还原"当时买的什么价"。
@Data
@TableName("package_plan")
public class PackagePlanEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    // STARTER / TEAM / BUSINESS / ENTERPRISE
    private String planCode;

    private String planName;

    // 月价，含基础席位
    private BigDecimal monthlyPrice;

    // 年付折扣系数，0.80 表示八折
    private BigDecimal yearDiscount;

    // 含基础席位数
    private Integer seatLimit;

    // 超出席位单价/席/月
    private BigDecimal seatPrice;

    // 项目上限，-1 不限
    private Integer projectLimit;

    private Integer auditDays;

    private Integer customRoleLimit;

    private Integer storageGb;

    private Integer apiLimit;

    private Integer trialDays;

    // 功能开关与配额快照，JSON 字符串
    private String featureJson;

    private Integer planVersion;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    // 1 上架 0 下架
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
