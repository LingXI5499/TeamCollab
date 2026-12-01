package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目成员，对应 project_member
@Data
@TableName("project_member")
public class ProjectMemberEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private Long memberId;
    private String joinStatus;
    private LocalDateTime joinedAt;
    private LocalDateTime leftAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
