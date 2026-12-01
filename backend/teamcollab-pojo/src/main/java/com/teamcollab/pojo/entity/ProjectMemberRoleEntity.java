package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 成员与项目角色关联，对应 project_member_role
@Data
@TableName("project_member_role")
public class ProjectMemberRoleEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private Long memberId;
    private Long roleId;
    private LocalDateTime createTime;
}
