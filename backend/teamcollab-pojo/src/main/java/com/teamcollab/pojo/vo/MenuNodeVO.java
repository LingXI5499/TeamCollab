package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 菜单树节点：平台、租户、项目三种菜单共用
@Data
public class MenuNodeVO {

    private Long id;

    private Long parentId;

    private String code;

    private String name;

    private String path;

    private String icon;

    private Integer visible;

    private Integer sortNo;

    private List<MenuNodeVO> children = new ArrayList<>();
}
