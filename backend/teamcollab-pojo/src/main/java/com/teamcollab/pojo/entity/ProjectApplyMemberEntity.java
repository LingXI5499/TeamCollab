package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目申请预招募成员，对应 project_apply_member
@Data
@TableName("project_apply_member")
public class ProjectApplyMemberEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long applyId;
    private Long memberId;
    private String suggestRoleCode;
    private LocalDateTime createTime;
}
