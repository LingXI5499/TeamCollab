package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 平台角色：PLATFORM_SUPER_ADMIN 全平台唯一，其余角色可自由创建
@Data
@TableName("platform_role")
public class PlatformRoleEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String roleCode;

    private String roleName;

    // 1 全平台唯一（超管），0 普通角色
    private Integer isUnique;

    private String dataScope;

    private Integer status;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
