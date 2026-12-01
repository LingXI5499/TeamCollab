package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 平台菜单新增/修改入参
@Data
public class PlatformMenuSaveRequest {

    @NotBlank(message = "菜单编码不能为空")
    private String menuCode;

    private Long parentId;

    @NotBlank(message = "菜单名称不能为空")
    private String menuName;

    @NotBlank(message = "路由地址不能为空")
    private String routePath;

    private String permCode;

    private Integer sortNo;

    private Integer visible;
}
