package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 团队成员：sys_user 在某个租户下的成员关系，对应 tenant_member
@Data
@TableName("tenant_member")
public class TenantMemberEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long userId;

    private String userName;

    private String email;

    private String phone;

    private String dept;

    private String teamRole;

    private String seatStatus;

    private LocalDateTime joinedAt;

    private LocalDateTime lastActive;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
