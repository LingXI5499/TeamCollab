package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 平台账号：只用于平台管理端，与租户成员账号体系隔离
@Data
@TableName("platform_admin")
public class PlatformAdminEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String username;

    private String password;

    private String realName;

    private String email;

    private String phone;

    private Integer status;

    private LocalDateTime lastLoginAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
