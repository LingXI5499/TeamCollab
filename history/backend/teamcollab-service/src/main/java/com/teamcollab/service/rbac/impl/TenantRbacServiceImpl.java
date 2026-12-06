package com.teamcollab.service.rbac.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.rbac.RbacManageMapper;
import com.teamcollab.mapper.rbac.TenantRbacMapper;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.TenantMenuVO;
import com.teamcollab.pojo.vo.TenantRoleVO;
import com.teamcollab.service.rbac.RbacService;
import com.teamcollab.service.rbac.TenantRbacService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 团队角色授权：OWNER 恒定只读，其余团队身份可配置；配置后统一提升权限版本让缓存失效
@Service
public class TenantRbacServiceImpl implements TenantRbacService {

    private static final String OWNER_ROLE_CODE = "TENANT_OWNER";

    private final TenantRbacMapper tenantRbacMapper;
    private final RbacManageMapper rbacManageMapper;
    private final RbacService rbacService;

    public TenantRbacServiceImpl(TenantRbacMapper tenantRbacMapper,
                                 RbacManageMapper rbacManageMapper,
                                 RbacService rbacService) {
        this.tenantRbacMapper = tenantRbacMapper;
        this.rbacManageMapper = rbacManageMapper;
        this.rbacService = rbacService;
    }

    @Override
    public List<TenantRoleVO> listRoles() {
        Long tenantId = UserContext.tenantId();
        List<TenantRoleVO> roles = tenantRbacMapper.selectRoles(tenantId);
        for (TenantRoleVO role : roles) {
            role.setPermissions(tenantRbacMapper.selectPermissionsByRole(tenantId, role.getId()));
            role.setMenuIds(tenantRbacMapper.selectMenuIdsByRole(tenantId, role.getId()));
            role.setMemberCount(tenantRbacMapper.countRoleMembers(tenantId, role.getId()));
            role.setPermissionCount(role.getPermissions().size());
        }
        return roles;
    }

    @Override
    public List<PermissionVO> listPermissions() {
        return rbacManageMapper.selectPermissions("TENANT").stream()
                .filter(item -> item.getStatus() != null && item.getStatus() == 1)
                .toList();
    }

    @Override
    public List<TenantMenuVO> menuTree() {
        Long tenantId = UserContext.tenantId();
        List<TenantMenuVO> nodes = tenantRbacMapper.selectMenus(tenantId);
        Map<Long, TenantMenuVO> indexed = new LinkedHashMap<>();
        nodes.forEach(node -> indexed.put(node.getId(), node));
        List<TenantMenuVO> roots = new ArrayList<>();
        for (TenantMenuVO node : nodes) {
            TenantMenuVO parent = node.getParentId() == null ? null : indexed.get(node.getParentId());
            // 父节点不存在的挂到根，避免菜单配置页漏项
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    @Transactional
    public void assignPermissions(Long roleId, RolePermissionAssignRequest request) {
        Long tenantId = UserContext.tenantId();
        TenantRoleVO role = requireEditableRole(tenantId, roleId);

        Set<String> requested = new LinkedHashSet<>();
        if (request.getPermissions() != null) {
            for (String code : request.getPermissions()) {
                if (code != null && !code.isBlank()) {
                    requested.add(code);
                }
            }
        }
        // 只允许授团队域权限，防止把平台/项目权限塞进团队角色造成越权
        Set<String> allowed = new LinkedHashSet<>();
        rbacManageMapper.selectPermissions("TENANT").stream()
                .filter(item -> item.getStatus() != null && item.getStatus() == 1)
                .forEach(item -> allowed.add(item.getPermCode()));
        for (String code : requested) {
            if (!allowed.contains(code)) {
                throw BusinessException.badRequest("权限不属于团队域或已停用：" + code);
            }
        }

        tenantRbacMapper.deleteRolePermissions(tenantId, roleId);
        for (String code : requested) {
            tenantRbacMapper.insertRolePermission(tenantId, roleId, code);
        }
        rbacService.bumpRbacVersion(tenantId);
    }

    @Override
    @Transactional
    public void assignMenus(Long roleId, RoleMenuAssignRequest request) {
        Long tenantId = UserContext.tenantId();
        requireEditableRole(tenantId, roleId);

        List<Long> menuIds = request.getMenuIds() == null ? List.of()
                : request.getMenuIds().stream().filter(id -> id != null).distinct().toList();
        if (!menuIds.isEmpty()) {
            int exists = tenantRbacMapper.countMenusByIds(tenantId, menuIds);
            if (exists != menuIds.size()) {
                throw BusinessException.badRequest("存在不属于当前团队的菜单");
            }
        }
        tenantRbacMapper.deleteRoleMenus(tenantId, roleId);
        for (Long menuId : menuIds) {
            tenantRbacMapper.insertRoleMenu(tenantId, roleId, menuId);
        }
        rbacService.bumpRbacVersion(tenantId);
    }

    private TenantRoleVO requireEditableRole(Long tenantId, Long roleId) {
        TenantRoleVO role = tenantRbacMapper.selectRole(tenantId, roleId);
        if (role == null) {
            throw BusinessException.badRequest("团队角色不存在");
        }
        // 组长是团队最高权限锚点，不允许在页面上裁剪，避免把自己锁在门外
        if (OWNER_ROLE_CODE.equals(role.getRoleCode())) {
            throw BusinessException.forbidden("组长权限为团队最高权限，不支持裁剪");
        }
        return role;
    }
}
