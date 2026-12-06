package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 团队菜单节点：团队角色分配菜单时使用
@Data
public class TenantMenuVO {

    private Long id;

    private Long parentId;

    private String menuCode;

    private String menuName;

    private String routePath;

    private String permCode;

    private Integer sortNo;

    private Integer visible;

    private Integer defaultVisible;

    private List<TenantMenuVO> children = new ArrayList<>();
}
