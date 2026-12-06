package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 平台菜单树节点：管理端需要 permCode 才能配置菜单与权限的对应关系
@Data
public class PlatformMenuVO {

    private Long id;

    private Long parentId;

    private String menuCode;

    private String menuName;

    private String routePath;

    private String permCode;

    private Integer sortNo;

    private Integer visible;

    private List<PlatformMenuVO> children = new ArrayList<>();
}
