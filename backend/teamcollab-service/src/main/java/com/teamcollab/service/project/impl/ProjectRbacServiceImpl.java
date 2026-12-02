package com.teamcollab.service.project.impl;

import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectRbacMapper;
import com.teamcollab.mapper.project.ProjectRoleMapper;
import com.teamcollab.mapper.rbac.RbacManageMapper;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.ProjectRbacVO;
import com.teamcollab.pojo.vo.TenantMenuVO;
import com.teamcollab.service.project.ProjectRbacService;
import com.teamcollab.service.rbac.RbacService;
import com.teamcollab.vo.ProjectRoleVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 项目角色配置：权限码限定 PROJECT 域，菜单限定在当前项目内
@Service
public class ProjectRbacServiceImpl implements ProjectRbacService {

    private final ProjectRbacMapper projectRbacMapper;
    private final ProjectRoleMapper projectRoleMapper;
    private final RbacManageMapper rbacManageMapper;
    private final RbacService rbacService;

    public ProjectRbacServiceImpl(ProjectRbacMapper projectRbacMapper,
                                  ProjectRoleMapper projectRoleMapper,
                                  RbacManageMapper rbacManageMapper,
                                  RbacService rbacService) {
        this.projectRbacMapper = projectRbacMapper;
        this.projectRoleMapper = projectRoleMapper;
        this.rbacManageMapper = rbacManageMapper;
        this.rbacService = rbacService;
    }

    @Override
    public ProjectRbacVO config(Long projectId) {
        String projectName = projectRbacMapper.selectProjectName(projectId);
        if (projectName == null) {
            throw BusinessException.badRequest("项目不存在或已归档");
        }
        ProjectRbacVO result = new ProjectRbacVO();
        result.setProjectId(projectId);
        result.setProjectName(projectName);

        List<ProjectRoleVO> roles = projectRoleMapper.selectRoleList(projectId);
        for (ProjectRoleVO role : roles) {
            role.setPermissions(projectRbacMapper.selectPermissionsByRole(projectId, role.getId()));
            role.setMenuIds(projectRbacMapper.selectMenuIdsByRole(projectId, role.getId()));
            role.setPermCount(role.getPermissions().size());
        }
        result.setRoles(roles);
        result.setPermissionCatalog(rbacManageMapper.selectPermissions("PROJECT").stream()
                .filter(item -> item.getStatus() != null && item.getStatus() == 1)
                .toList());
        result.setMenus(buildMenuTree(projectRbacMapper.selectMenus(projectId)));
        return result;
    }

    @Override
    @Transactional
    public void assignPermissions(Long projectId, Long roleId, RolePermissionAssignRequest request) {
        ProjectRoleVO role = requireRole(projectId, roleId);
        // 项目负责人是项目内最高角色，固定保留全量项目权限，避免误删后项目失控
        if ("PROJECT_LEAD".equals(role.getRoleCode())) {
            throw BusinessException.forbidden("项目负责人权限为项目内最高权限，不支持裁剪");
        }
        Set<String> requested = new LinkedHashSet<>();
        if (request.getPermissions() != null) {
            request.getPermissions().stream()
                    .filter(code -> code != null && !code.isBlank())
                    .forEach(requested::add);
        }
        Set<String> allowed = new LinkedHashSet<>();
        rbacManageMapper.selectPermissions("PROJECT").stream()
                .filter(item -> item.getStatus() != null && item.getStatus() == 1)
                .forEach(item -> allowed.add(item.getPermCode()));
        for (String code : requested) {
            if (!allowed.contains(code)) {
                throw BusinessException.badRequest("权限不属于项目域或已停用：" + code);
            }
        }
        projectRbacMapper.deleteRolePermissions(projectId, roleId);
        for (String code : requested) {
            projectRbacMapper.insertRolePermission(projectId, roleId, code);
        }
        // 项目权限缓存按项目维度存在，提升租户版本可一并失效
        rbacService.bumpRbacVersion(com.teamcollab.context.UserContext.tenantId());
    }

    @Override
    @Transactional
    public void assignMenus(Long projectId, Long roleId, RoleMenuAssignRequest request) {
        requireRole(projectId, roleId);
        List<Long> menuIds = request.getMenuIds() == null ? List.of()
                : request.getMenuIds().stream().filter(id -> id != null).distinct().toList();
        if (!menuIds.isEmpty() && projectRbacMapper.countMenusByIds(projectId, menuIds) != menuIds.size()) {
            throw BusinessException.badRequest("存在不属于当前项目的菜单");
        }
        projectRbacMapper.deleteRoleMenus(projectId, roleId);
        for (Long menuId : menuIds) {
            projectRbacMapper.insertRoleMenu(projectId, roleId, menuId);
        }
        rbacService.bumpRbacVersion(com.teamcollab.context.UserContext.tenantId());
    }

    private ProjectRoleVO requireRole(Long projectId, Long roleId) {
        ProjectRoleVO role = projectRbacMapper.selectRole(projectId, roleId);
        if (role == null) {
            throw BusinessException.badRequest("项目角色不存在");
        }
        return role;
    }

    private List<TenantMenuVO> buildMenuTree(List<TenantMenuVO> nodes) {
        Map<Long, TenantMenuVO> indexed = new LinkedHashMap<>();
        nodes.forEach(node -> indexed.put(node.getId(), node));
        List<TenantMenuVO> roots = new ArrayList<>();
        for (TenantMenuVO node : nodes) {
            TenantMenuVO parent = node.getParentId() == null ? null : indexed.get(node.getParentId());
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }
}
