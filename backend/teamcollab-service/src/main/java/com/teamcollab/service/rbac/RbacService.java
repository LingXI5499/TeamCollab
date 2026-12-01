package com.teamcollab.service.rbac;

import com.teamcollab.context.LoginUser;
import com.teamcollab.pojo.vo.MenuNodeVO;
import com.teamcollab.pojo.vo.PermissionSetVO;

import java.util.List;
import java.util.Map;
import java.util.Set;

// 三域 RBAC：权限集合、菜单树与批量校验
public interface RbacService {

    PermissionSetVO permissionSet(LoginUser current, Long projectId);

    List<MenuNodeVO> menuTree(LoginUser current, Long projectId);

    Map<String, Boolean> checkPermissions(LoginUser current, List<String> permissions, Long projectId);

    long rbacVersion(Long tenantId);

    // 角色/菜单/权限分配后调用，让 tenant 维度的权限缓存整体失效
    void bumpRbacVersion(Long tenantId);
}
