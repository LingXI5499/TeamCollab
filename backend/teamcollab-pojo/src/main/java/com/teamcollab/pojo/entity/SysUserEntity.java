package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 全局用户：一个自然人一个账号，可加入多个租户，对应 sys_user
@Data
@TableName("sys_user")
public class SysUserEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String email;

    private String phone;

    private String passwordHash;

    private String realName;

    private String avatarUrl;

    private String twoFactorSecret;

    private Integer twoFactorEnabled;

    private LocalDateTime emailVerifiedAt;

    private LocalDateTime phoneVerifiedAt;

    private Integer status;

    private LocalDateTime lastLoginAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
