package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 统一权限目录：三域共用的权限码定义，perm_code 全局唯一
@Data
@TableName("permission")
public class PermissionEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String permCode;

    private String permName;

    // PLATFORM / TENANT / PROJECT
    private String scope;

    // MENU / BUTTON / API
    private String permType;

    private String permGroup;

    private Integer status;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
