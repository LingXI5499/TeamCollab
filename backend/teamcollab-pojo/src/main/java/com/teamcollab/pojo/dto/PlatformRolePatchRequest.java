package com.teamcollab.pojo.dto;

import lombok.Data;

// 平台角色局部修改：当前只支持启停
@Data
public class PlatformRolePatchRequest {

    private Integer status;
}
