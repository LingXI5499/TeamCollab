package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 项目，对应 project
@Data
@TableName("project")
public class ProjectEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private String projectCode;
    private String projectName;
    private String goal;
    private String description;
    private Long templateId;
    private Integer templateVersion;
    private String templateContentHash;
    private String industry;
    private Long ownerMemberId;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer rolePolicyVersion;
    private String verifierPolicy;
    private Long defaultVerifierMemberId;
    private String status;
    private Integer customized;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer isDeleted;
}
