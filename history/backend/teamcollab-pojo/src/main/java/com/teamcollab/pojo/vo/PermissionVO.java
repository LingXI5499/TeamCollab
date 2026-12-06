package com.teamcollab.pojo.vo;

import lombok.Data;

// 权限目录条目
@Data
public class PermissionVO {

    private Long id;

    private String permCode;

    private String permName;

    private String scope;

    private String permType;

    private String permGroup;

    private Integer status;

    private String remark;
}
