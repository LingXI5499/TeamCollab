package com.teamcollab.controller.rbac;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.TenantMenuVO;
import com.teamcollab.pojo.vo.TenantRoleVO;
import com.teamcollab.service.rbac.TenantRbacService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 团队角色权限菜单：平台角色之外的租户级 RBAC 管理入口
@RestController
@RequestMapping("/api/tenant")
public class TenantRbacController {

    private final TenantRbacService tenantRbacService;

    public TenantRbacController(TenantRbacService tenantRbacService) {
        this.tenantRbacService = tenantRbacService;
    }

    @GetMapping("/roles")
    @RequirePerm("team:role:view")
    public List<TenantRoleVO> listRoles() {
        return tenantRbacService.listRoles();
    }

    @GetMapping("/permissions")
    @RequirePerm("team:role:view")
    public List<PermissionVO> listPermissions() {
        return tenantRbacService.listPermissions();
    }

    @GetMapping("/menus")
    @RequirePerm("team:role:view")
    public List<TenantMenuVO> menuTree() {
        return tenantRbacService.menuTree();
    }

    @PutMapping("/roles/{id}/permissions")
    @RequirePerm("team:role:manage")
    public void assignPermissions(@PathVariable("id") Long id,
                                  @RequestBody RolePermissionAssignRequest request) {
        tenantRbacService.assignPermissions(id, request);
    }

    @PutMapping("/roles/{id}/menus")
    @RequirePerm("team:menu:manage")
    public void assignMenus(@PathVariable("id") Long id,
                            @RequestBody RoleMenuAssignRequest request) {
        tenantRbacService.assignMenus(id, request);
    }
}
