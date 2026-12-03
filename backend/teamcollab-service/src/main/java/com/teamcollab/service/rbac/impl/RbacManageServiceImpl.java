package com.teamcollab.service.rbac.impl;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.rbac.OperationLogMapper;
import com.teamcollab.mapper.rbac.RbacManageMapper;
import com.teamcollab.pojo.dto.PermissionSaveRequest;
import com.teamcollab.pojo.dto.PlatformMenuPatchRequest;
import com.teamcollab.pojo.dto.PlatformMenuSaveRequest;
import com.teamcollab.pojo.dto.PlatformRolePatchRequest;
import com.teamcollab.pojo.dto.PlatformRoleSaveRequest;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.entity.OperationLogEntity;
import com.teamcollab.pojo.entity.PermissionEntity;
import com.teamcollab.pojo.entity.PlatformMenuEntity;
import com.teamcollab.pojo.entity.PlatformRoleEntity;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.PlatformMenuVO;
import com.teamcollab.pojo.vo.PlatformRoleVO;
import com.teamcollab.pojo.vo.RoleAssignResultVO;
import com.teamcollab.service.rbac.RbacManageService;
import com.teamcollab.utils.IdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// 平台域 RBAC 管理实现：权限目录、平台角色、平台菜单
@Service
public class RbacManageServiceImpl implements RbacManageService {

    private static final String SCOPE_PLATFORM = "PLATFORM";
    private static final String SCOPE_TENANT = "TENANT";
    private static final String SCOPE_PROJECT = "PROJECT";
    private static final String SUPER_ADMIN_ROLE = "PLATFORM_SUPER_ADMIN";
    private static final String SUPPORT_ROLE = "PLATFORM_SUPPORT";
    private static final Set<String> PERM_TYPES = Set.of("MENU", "BUTTON", "API");
    private static final Set<String> ROLE_DATA_SCOPES = Set.of("ALL", "TENANT_SERVICE");
    private static final Pattern ROLE_CODE_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]{2,63}$");

    // MVP 客服角色白名单：租户、订单、工单三组，其余平台能力一律不可分配
    private static final Set<String> SUPPORT_ALLOWED = Set.of(
            "platform:tenant:list",
            "platform:tenant:detail",
            "platform:tenant:create",
            "platform:tenant:update",
            "platform:tenant:suspend",
            "platform:order:view",
            "platform:order:manage",
            "platform:ticket:view",
            "platform:ticket:assign",
            "platform:ticket:close"
    );

    private final RbacManageMapper rbacManageMapper;
    private final OperationLogMapper operationLogMapper;
    private final IdGenerator idGenerator;

    public RbacManageServiceImpl(RbacManageMapper rbacManageMapper,
                                 OperationLogMapper operationLogMapper,
                                 IdGenerator idGenerator) {
        this.rbacManageMapper = rbacManageMapper;
        this.operationLogMapper = operationLogMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<PermissionVO> listPermissions(String scope) {
        String normalized = scope == null || scope.isBlank() ? null : scope.trim().toUpperCase(Locale.ROOT);
        if (normalized != null && !isValidScope(normalized)) {
            throw BusinessException.badRequest("scope 仅支持 PLATFORM/TENANT/PROJECT");
        }
        return rbacManageMapper.selectPermissions(normalized);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionVO createPermission(PermissionSaveRequest request) {
        String permCode = request.getPermCode().trim();
        String scope = normalizeScope(request.getScope());
        String permType = normalizePermType(request.getPermType());
        validateScopeCode(scope, permCode);

        if (rbacManageMapper.selectPermissionByCode(permCode) != null) {
            throw BusinessException.conflict("权限码已存在：" + permCode);
        }

        LocalDateTime now = LocalDateTime.now();
        PermissionEntity entity = new PermissionEntity();
        entity.setId(idGenerator.nextId());
        entity.setPermCode(permCode);
        entity.setPermName(request.getPermName().trim());
        entity.setScope(scope);
        entity.setPermType(permType);
        entity.setPermGroup(request.getPermGroup().trim());
        entity.setStatus(normalizeStatus(request.getStatus()));
        entity.setRemark(request.getRemark());
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        rbacManageMapper.insertPermission(entity);
        writeLog("PERMISSION_CREATE", "PERMISSION", entity.getId(), "新增权限 " + permCode);
        return toPermissionVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionVO updatePermission(Long id, PermissionSaveRequest request) {
        PermissionEntity existing = rbacManageMapper.selectPermissionById(id);
        if (existing == null) {
            throw BusinessException.notFound("权限不存在");
        }
        String permCode = request.getPermCode().trim();
        String scope = normalizeScope(request.getScope());
        String permType = normalizePermType(request.getPermType());
        validateScopeCode(scope, permCode);

        boolean codeChanged = !permCode.equals(existing.getPermCode());
        boolean scopeChanged = !scope.equals(existing.getScope());
        if ((codeChanged || scopeChanged) && permissionReferenced(existing.getPermCode())) {
            throw BusinessException.conflict("权限码已被角色引用，不能修改权限码或归属域");
        }
        if (codeChanged && rbacManageMapper.selectPermissionByCode(permCode) != null) {
            throw BusinessException.conflict("权限码已存在：" + permCode);
        }

        existing.setPermCode(permCode);
        existing.setPermName(request.getPermName().trim());
        existing.setScope(scope);
        existing.setPermType(permType);
        existing.setPermGroup(request.getPermGroup().trim());
        existing.setStatus(normalizeStatus(request.getStatus()));
        existing.setRemark(request.getRemark());
        existing.setUpdateTime(LocalDateTime.now());
        rbacManageMapper.updatePermission(existing);
        writeLog("PERMISSION_UPDATE", "PERMISSION", existing.getId(), "修改权限 " + permCode);
        return toPermissionVO(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePermission(Long id) {
        PermissionEntity existing = rbacManageMapper.selectPermissionById(id);
        if (existing == null) {
            throw BusinessException.notFound("权限不存在");
        }
        // 权限码被角色或菜单引用时不能物理删除，否则会留下悬空授权
        if (permissionReferenced(existing.getPermCode()) || rbacManageMapper.countMenuRef(existing.getPermCode()) > 0) {
            throw BusinessException.conflict("权限码已被角色或菜单引用，不能删除");
        }
        rbacManageMapper.deletePermission(id);
        writeLog("PERMISSION_DELETE", "PERMISSION", id, "删除权限 " + existing.getPermCode());
    }

    @Override
    public List<PlatformRoleVO> listRoles() {
        List<PlatformRoleVO> roles = rbacManageMapper.selectRoles();
        for (PlatformRoleVO role : roles) {
            role.setPermissions(rbacManageMapper.selectPermissionCodesByRole(role.getId()));
            role.setMenuIds(rbacManageMapper.selectMenuIdsByRole(role.getId()));
        }
        return roles;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformRoleVO createRole(PlatformRoleSaveRequest request) {
        String roleCode = request.getRoleCode() == null ? "" : request.getRoleCode().trim().toUpperCase(Locale.ROOT);
        if (!ROLE_CODE_PATTERN.matcher(roleCode).matches()) {
            throw BusinessException.badRequest("角色编码需为大写字母、数字或下划线，且以字母开头");
        }
        if (SUPER_ADMIN_ROLE.equals(roleCode)) {
            throw BusinessException.conflict("超级管理员角色唯一，不能重复创建");
        }
        if (rbacManageMapper.selectRoleByCode(roleCode) != null) {
            throw BusinessException.conflict("角色编码已存在：" + roleCode);
        }

        LocalDateTime now = LocalDateTime.now();
        PlatformRoleEntity entity = new PlatformRoleEntity();
        entity.setId(idGenerator.nextId());
        entity.setRoleCode(roleCode);
        entity.setRoleName(request.getRoleName().trim());
        entity.setIsUnique(0);
        entity.setDataScope(normalizeDataScope(request.getDataScope()));
        entity.setStatus(normalizeStatus(request.getStatus()));
        entity.setRemark(request.getRemark());
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setIsDeleted(0);
        try {
            rbacManageMapper.insertRole(entity);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("角色编码已存在：" + roleCode);
        }
        writeLog("ROLE_CREATE", "PLATFORM_ROLE", entity.getId(), "新增平台角色 " + roleCode);
        return getRole(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRole(Long id, PlatformRoleSaveRequest request) {
        PlatformRoleEntity existing = requireRole(id);
        if (SUPER_ADMIN_ROLE.equals(existing.getRoleCode())) {
            throw BusinessException.conflict("超级管理员角色为系统内置，不允许修改");
        }
        existing.setRoleName(request.getRoleName().trim());
        existing.setDataScope(normalizeDataScope(request.getDataScope()));
        existing.setStatus(normalizeStatus(request.getStatus()));
        existing.setRemark(request.getRemark());
        existing.setUpdateTime(LocalDateTime.now());
        rbacManageMapper.updateRole(existing);
        writeLog("ROLE_UPDATE", "PLATFORM_ROLE", id, "修改平台角色 " + existing.getRoleCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long id) {
        PlatformRoleEntity existing = requireRole(id);
        if (SUPER_ADMIN_ROLE.equals(existing.getRoleCode()) || SUPPORT_ROLE.equals(existing.getRoleCode())
                || Integer.valueOf(1).equals(existing.getIsUnique())) {
            throw BusinessException.conflict("内置角色不允许删除");
        }
        if (rbacManageMapper.countAdminsByRole(id) > 0) {
            throw BusinessException.conflict("角色已绑定账号，不能删除，请先调整账号角色");
        }
        rbacManageMapper.softDeleteRole(id, LocalDateTime.now());
        writeLog("ROLE_DELETE", "PLATFORM_ROLE", id, "删除平台角色 " + existing.getRoleCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void patchRole(Long id, PlatformRolePatchRequest request) {
        PlatformRoleEntity existing = requireRole(id);
        if (SUPER_ADMIN_ROLE.equals(existing.getRoleCode())) {
            throw BusinessException.conflict("超级管理员角色不允许停用");
        }
        if (request.getStatus() == null || (request.getStatus() != 0 && request.getStatus() != 1)) {
            throw BusinessException.badRequest("status 仅支持 0 停用 / 1 启用");
        }
        rbacManageMapper.updateRoleStatus(id, request.getStatus());
        writeLog("ROLE_STATUS", "PLATFORM_ROLE", id, "平台角色状态改为 " + request.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleAssignResultVO assignRolePermissions(Long id, RolePermissionAssignRequest request) {
        PlatformRoleEntity role = requireRole(id);
        if (SUPER_ADMIN_ROLE.equals(role.getRoleCode())) {
            throw BusinessException.conflict("超级管理员的权限恒等于平台全量，不允许单独增删");
        }
        List<String> codes = normalizeCodes(request.getPermissions());
        validatePlatformPermissions(codes);
        if (SUPPORT_ROLE.equals(role.getRoleCode())) {
            for (String code : codes) {
                if (!SUPPORT_ALLOWED.contains(code)) {
                    throw BusinessException.conflict("客服角色不能获得该权限：" + code);
                }
            }
        }

        rbacManageMapper.deleteRolePermissions(id);
        if (!codes.isEmpty()) {
            rbacManageMapper.insertRolePermissions(id, codes);
        }
        writeLog("ROLE_PERM_ASSIGN", "PLATFORM_ROLE", id, "分配权限 " + codes.size() + " 条");

        RoleAssignResultVO result = new RoleAssignResultVO();
        result.setRoleId(id);
        result.setPermCount(codes.size());
        // 平台权限不走租户版本号缓存，返回 0 表示即时生效
        result.setRbacVersion(0L);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoleMenus(Long id, RoleMenuAssignRequest request) {
        PlatformRoleEntity role = requireRole(id);
        if (SUPER_ADMIN_ROLE.equals(role.getRoleCode())) {
            throw BusinessException.conflict("超级管理员的菜单恒为平台全量，不允许单独调整");
        }
        List<Long> menuIds = request.getMenuIds() == null ? Collections.emptyList() : request.getMenuIds();
        List<Long> distinct = new ArrayList<>(new LinkedHashSet<>(menuIds));
        for (Long menuId : distinct) {
            if (menuId == null || rbacManageMapper.selectMenuById(menuId) == null) {
                throw BusinessException.conflict("菜单不存在：" + menuId);
            }
        }
        rbacManageMapper.deleteRoleMenus(id);
        if (!distinct.isEmpty()) {
            rbacManageMapper.insertRoleMenus(id, distinct);
        }
        writeLog("ROLE_MENU_ASSIGN", "PLATFORM_ROLE", id, "分配菜单 " + distinct.size() + " 个");
    }

    @Override
    public List<PlatformMenuVO> menuTree() {
        return buildMenuTree(rbacManageMapper.selectMenus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformMenuVO createMenu(PlatformMenuSaveRequest request) {
        String menuCode = request.getMenuCode().trim();
        if (rbacManageMapper.selectMenuByCode(menuCode) != null) {
            throw BusinessException.conflict("菜单编码已存在：" + menuCode);
        }
        Long parentId = request.getParentId() == null ? 0L : request.getParentId();
        if (parentId != 0L && rbacManageMapper.selectMenuById(parentId) == null) {
            throw BusinessException.badRequest("父菜单不存在");
        }
        validateMenuPermission(request.getPermCode());

        LocalDateTime now = LocalDateTime.now();
        PlatformMenuEntity entity = new PlatformMenuEntity();
        entity.setId(idGenerator.nextId());
        entity.setMenuCode(menuCode);
        entity.setParentId(parentId);
        entity.setMenuName(request.getMenuName().trim());
        entity.setRoutePath(request.getRoutePath().trim());
        entity.setPermCode(blankToNull(request.getPermCode()));
        entity.setSortNo(request.getSortNo() == null ? 100 : request.getSortNo());
        entity.setVisible(request.getVisible() == null ? 1 : normalizeVisible(request.getVisible()));
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setIsDeleted(0);
        try {
            rbacManageMapper.insertMenu(entity);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("菜单编码已存在：" + menuCode);
        }
        writeLog("MENU_CREATE", "PLATFORM_MENU", entity.getId(), "新增平台菜单 " + menuCode);
        return toMenuVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMenu(Long id, PlatformMenuSaveRequest request) {
        PlatformMenuEntity existing = requireMenu(id);
        String menuCode = request.getMenuCode().trim();
        if (!menuCode.equals(existing.getMenuCode())) {
            PlatformMenuEntity sameCode = rbacManageMapper.selectMenuByCode(menuCode);
            if (sameCode != null) {
                throw BusinessException.conflict("菜单编码已存在：" + menuCode);
            }
        }
        Long parentId = request.getParentId() == null ? 0L : request.getParentId();
        if (parentId.equals(id)) {
            throw BusinessException.badRequest("父菜单不能是自身");
        }
        if (parentId != 0L && rbacManageMapper.selectMenuById(parentId) == null) {
            throw BusinessException.badRequest("父菜单不存在");
        }
        validateMenuPermission(request.getPermCode());

        existing.setMenuCode(menuCode);
        existing.setParentId(parentId);
        existing.setMenuName(request.getMenuName().trim());
        existing.setRoutePath(request.getRoutePath().trim());
        existing.setPermCode(blankToNull(request.getPermCode()));
        existing.setSortNo(request.getSortNo() == null ? existing.getSortNo() : request.getSortNo());
        existing.setVisible(request.getVisible() == null ? existing.getVisible() : normalizeVisible(request.getVisible()));
        existing.setUpdateTime(LocalDateTime.now());
        rbacManageMapper.updateMenu(existing);
        writeLog("MENU_UPDATE", "PLATFORM_MENU", id, "修改平台菜单 " + menuCode);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void patchMenu(Long id, PlatformMenuPatchRequest request) {
        requireMenu(id);
        if (request.getVisible() == null && request.getSortNo() == null) {
            throw BusinessException.badRequest("visible 与 sortNo 至少传一个");
        }
        Integer visible = request.getVisible() == null ? null : normalizeVisible(request.getVisible());
        rbacManageMapper.updateMenuVisibleSort(id, visible, request.getSortNo());
        writeLog("MENU_PATCH", "PLATFORM_MENU", id, "调整菜单显隐或排序");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMenu(Long id) {
        PlatformMenuEntity existing = requireMenu(id);
        if (rbacManageMapper.countMenuChildren(id) > 0) {
            throw BusinessException.conflict("菜单存在子菜单，不能删除");
        }
        // 删除菜单时同步解除角色绑定，避免留下指向已删菜单的悬空关联
        rbacManageMapper.deleteMenuRoles(id);
        rbacManageMapper.softDeleteMenu(id, LocalDateTime.now());
        writeLog("MENU_DELETE", "PLATFORM_MENU", id, "删除平台菜单 " + existing.getMenuCode());
    }

    // 平台 RBAC 变更写审计账本：操作人与变更对象都落库，便于事后追溯
    private void writeLog(String action, String objectType, Long objectId, String remark) {
        LoginUser user = UserContext.get();
        OperationLogEntity log = new OperationLogEntity();
        log.setId(idGenerator.nextId());
        log.setLogType("AUDIT");
        log.setActorType(user == null ? "SYSTEM" : user.getPrincipalType());
        log.setActorId(user == null ? null : user.getPrincipalId());
        log.setAction(action);
        log.setObjectType(objectType);
        log.setObjectId(objectId);
        log.setResult("SUCCESS");
        log.setRemark(remark);
        log.setCreateTime(LocalDateTime.now());
        operationLogMapper.insertLog(log);
    }

    private PlatformRoleVO getRole(Long id) {
        for (PlatformRoleVO role : listRoles()) {
            if (role.getId().equals(id)) {
                return role;
            }
        }
        throw BusinessException.notFound("角色不存在");
    }

    private PlatformRoleEntity requireRole(Long id) {
        PlatformRoleEntity role = rbacManageMapper.selectRoleById(id);
        if (role == null) {
            throw BusinessException.notFound("角色不存在");
        }
        return role;
    }

    private PlatformMenuEntity requireMenu(Long id) {
        PlatformMenuEntity menu = rbacManageMapper.selectMenuById(id);
        if (menu == null) {
            throw BusinessException.notFound("菜单不存在");
        }
        return menu;
    }

    private void validatePlatformPermissions(List<String> codes) {
        if (codes.isEmpty()) {
            return;
        }
        List<PermissionVO> found = rbacManageMapper.selectPermissionsByCodes(codes);
        Map<String, PermissionVO> byCode = new LinkedHashMap<>();
        for (PermissionVO permission : found) {
            byCode.put(permission.getPermCode(), permission);
        }
        for (String code : codes) {
            PermissionVO permission = byCode.get(code);
            if (permission == null) {
                throw BusinessException.conflict("权限码不存在：" + code);
            }
            if (!SCOPE_PLATFORM.equals(permission.getScope())) {
                throw BusinessException.conflict("权限码 scope 不匹配：" + code + " 属于 " + permission.getScope());
            }
        }
    }

    private void validateMenuPermission(String permCode) {
        String code = blankToNull(permCode);
        if (code == null) {
            return;
        }
        PermissionEntity permission = rbacManageMapper.selectPermissionByCode(code);
        if (permission == null) {
            throw BusinessException.badRequest("绑定权限码不存在：" + code);
        }
        if (!SCOPE_PLATFORM.equals(permission.getScope())) {
            throw BusinessException.conflict("菜单只能绑定 PLATFORM 域权限码：" + code);
        }
    }

    private void validateScopeCode(String scope, String permCode) {
        String prefix = switch (scope) {
            case SCOPE_PLATFORM -> "platform:";
            case SCOPE_TENANT -> "team:";
            case SCOPE_PROJECT -> "project:";
            default -> throw BusinessException.badRequest("scope 仅支持 PLATFORM/TENANT/PROJECT");
        };
        if (!permCode.startsWith(prefix)) {
            throw BusinessException.conflict("权限码与归属域不匹配：" + scope + " 需以 " + prefix + " 开头");
        }
    }

    private boolean permissionReferenced(String permCode) {
        return rbacManageMapper.countPlatformRoleRef(permCode) > 0
                || rbacManageMapper.countTenantRoleRef(permCode) > 0
                || rbacManageMapper.countProjectRoleRef(permCode) > 0;
    }

    private List<PlatformMenuVO> buildMenuTree(List<PlatformMenuVO> nodes) {
        Map<Long, PlatformMenuVO> byId = new LinkedHashMap<>();
        for (PlatformMenuVO node : nodes) {
            byId.put(node.getId(), node);
        }
        List<PlatformMenuVO> roots = new ArrayList<>();
        for (PlatformMenuVO node : nodes) {
            Long parentId = node.getParentId();
            PlatformMenuVO parent = parentId == null ? null : byId.get(parentId);
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private List<String> normalizeCodes(List<String> codes) {
        if (codes == null) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> distinct = new LinkedHashSet<>();
        for (String code : codes) {
            if (code != null && !code.isBlank()) {
                distinct.add(code.trim());
            }
        }
        return new ArrayList<>(distinct);
    }

    private String normalizeScope(String scope) {
        String value = scope == null ? "" : scope.trim().toUpperCase(Locale.ROOT);
        if (!isValidScope(value)) {
            throw BusinessException.badRequest("scope 仅支持 PLATFORM/TENANT/PROJECT");
        }
        return value;
    }

    private boolean isValidScope(String scope) {
        return SCOPE_PLATFORM.equals(scope) || SCOPE_TENANT.equals(scope) || SCOPE_PROJECT.equals(scope);
    }

    private String normalizePermType(String permType) {
        String value = permType == null ? "" : permType.trim().toUpperCase(Locale.ROOT);
        if (!PERM_TYPES.contains(value)) {
            throw BusinessException.badRequest("permType 仅支持 MENU/BUTTON/API");
        }
        return value;
    }

    private String normalizeDataScope(String dataScope) {
        if (dataScope == null || dataScope.isBlank()) {
            return "ALL";
        }
        String value = dataScope.trim().toUpperCase(Locale.ROOT);
        if (!ROLE_DATA_SCOPES.contains(value)) {
            throw BusinessException.badRequest("dataScope 仅支持 ALL/TENANT_SERVICE");
        }
        return value;
    }

    private Integer normalizeStatus(Integer status) {
        if (status == null) {
            return 1;
        }
        if (status != 0 && status != 1) {
            throw BusinessException.badRequest("status 仅支持 0 停用 / 1 启用");
        }
        return status;
    }

    private Integer normalizeVisible(Integer visible) {
        if (visible != 0 && visible != 1) {
            throw BusinessException.badRequest("visible 仅支持 0 隐藏 / 1 可见");
        }
        return visible;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private PermissionVO toPermissionVO(PermissionEntity entity) {
        PermissionVO vo = new PermissionVO();
        vo.setId(entity.getId());
        vo.setPermCode(entity.getPermCode());
        vo.setPermName(entity.getPermName());
        vo.setScope(entity.getScope());
        vo.setPermType(entity.getPermType());
        vo.setPermGroup(entity.getPermGroup());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    private PlatformMenuVO toMenuVO(PlatformMenuEntity entity) {
        PlatformMenuVO vo = new PlatformMenuVO();
        vo.setId(entity.getId());
        vo.setParentId(entity.getParentId());
        vo.setMenuCode(entity.getMenuCode());
        vo.setMenuName(entity.getMenuName());
        vo.setRoutePath(entity.getRoutePath());
        vo.setPermCode(entity.getPermCode());
        vo.setSortNo(entity.getSortNo());
        vo.setVisible(entity.getVisible());
        return vo;
    }
}
