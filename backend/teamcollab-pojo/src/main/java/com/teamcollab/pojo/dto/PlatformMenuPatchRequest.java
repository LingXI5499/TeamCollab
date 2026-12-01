package com.teamcollab.pojo.dto;

import lombok.Data;

// 平台菜单局部修改：显隐与排序
@Data
public class PlatformMenuPatchRequest {

    private Integer visible;

    private Integer sortNo;
}
