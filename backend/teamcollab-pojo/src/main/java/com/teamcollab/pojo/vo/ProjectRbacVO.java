package com.teamcollab.pojo.vo;

import com.teamcollab.vo.ProjectRoleVO;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 项目 RBAC 配置：角色、权限目录与菜单一次返回，避免前端串行请求
@Data
public class ProjectRbacVO {

    private Long projectId;

    private String projectName;

    private List<ProjectRoleVO> roles = new ArrayList<>();

    private List<PermissionVO> permissionCatalog = new ArrayList<>();

    private List<TenantMenuVO> menus = new ArrayList<>();
}
