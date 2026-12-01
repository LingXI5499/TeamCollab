package com.teamcollab.service.platform.impl;

import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.platform.PlatformAdminMapper;
import com.teamcollab.mapper.rbac.RbacManageMapper;
import com.teamcollab.pojo.dto.PlatformAdminCreateRequest;
import com.teamcollab.pojo.dto.PlatformAdminRoleAssignRequest;
import com.teamcollab.pojo.dto.PlatformAdminStatusRequest;
import com.teamcollab.pojo.dto.PlatformAdminUpdateRequest;
import com.teamcollab.pojo.entity.PlatformAdminEntity;
import com.teamcollab.pojo.entity.PlatformRoleEntity;
import com.teamcollab.pojo.vo.PlatformAdminVO;
import com.teamcollab.service.platform.PlatformAdminService;
import com.teamcollab.utils.IdGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

// 平台账号管理实现：新建客服账号、改资料、启停、授角色与超管转让
@Service
public class PlatformAdminServiceImpl implements PlatformAdminService {

    private static final String SUPER_ADMIN_ROLE = "PLATFORM_SUPER_ADMIN";
    private static final String SUPPORT_ROLE = "PLATFORM_SUPPORT";

    private final PlatformAdminMapper platformAdminMapper;
    private final RbacManageMapper rbacManageMapper;
    private final PasswordEncoder passwordEncoder;
    private final IdGenerator idGenerator;

    public PlatformAdminServiceImpl(PlatformAdminMapper platformAdminMapper,
                                    RbacManageMapper rbacManageMapper,
                                    PasswordEncoder passwordEncoder,
                                    IdGenerator idGenerator) {
        this.platformAdminMapper = platformAdminMapper;
        this.rbacManageMapper = rbacManageMapper;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<PlatformAdminVO> listAdmins() {
        List<PlatformAdminVO> admins = platformAdminMapper.selectAdmins();
        for (PlatformAdminVO admin : admins) {
            admin.setRoleCodes(platformAdminMapper.selectRoleCodesByAdmin(admin.getId()));
            admin.setRoleNames(platformAdminMapper.selectRoleNamesByAdmin(admin.getId()));
        }
        return admins;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformAdminVO createAdmin(PlatformAdminCreateRequest request) {
        String username = request.getUsername().trim();
        if (platformAdminMapper.selectAdminByUsername(username) != null) {
            throw BusinessException.conflict("登录名已存在：" + username);
        }
        String rawPassword = request.getPassword();
        if (rawPassword.length() < 8) {
            throw BusinessException.badRequest("密码至少 8 位");
        }

        List<String> roleCodes = normalizeRoleCodes(request.getRoleCodes());
        if (roleCodes.isEmpty()) {
            roleCodes = new ArrayList<>(List.of(SUPPORT_ROLE));
        }
        // 新建账号只能绑定客服角色，超管只能通过转让产生
        for (String roleCode : roleCodes) {
            if (!SUPPORT_ROLE.equals(roleCode)) {
                throw BusinessException.conflict("新建账号只能绑定客服角色");
            }
        }
        PlatformRoleEntity supportRole = rbacManageMapper.selectRoleByCode(SUPPORT_ROLE);
        if (supportRole == null) {
            throw BusinessException.conflict("客服角色不存在，请检查初始化数据");
        }

        LocalDateTime now = LocalDateTime.now();
        PlatformAdminEntity entity = new PlatformAdminEntity();
        entity.setId(idGenerator.nextId());
        entity.setUsername(username);
        entity.setPassword(passwordEncoder.encode(rawPassword));
        entity.setRealName(request.getRealName().trim());
        entity.setEmail(blankToNull(request.getEmail()));
        entity.setPhone(blankToNull(request.getPhone()));
        entity.setStatus(1);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setIsDeleted(0);
        try {
            platformAdminMapper.insertAdmin(entity);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("登录名或邮箱已存在");
        }
        platformAdminMapper.insertAdminRole(entity.getId(), supportRole.getId(), SUPPORT_ROLE);
        return toAdminVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAdmin(Long id, PlatformAdminUpdateRequest request) {
        PlatformAdminEntity existing = requireAdmin(id);
        if (request.getRealName() != null && !request.getRealName().isBlank()) {
            existing.setRealName(request.getRealName().trim());
        }
        existing.setEmail(blankToNull(request.getEmail()));
        existing.setPhone(blankToNull(request.getPhone()));
        existing.setUpdateTime(LocalDateTime.now());
        try {
            platformAdminMapper.updateAdmin(existing);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("邮箱已被其他平台账号使用");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, PlatformAdminStatusRequest request) {
        PlatformAdminEntity existing = requireAdmin(id);
        Integer status = request.getStatus();
        if (status == null || (status != 0 && status != 1)) {
            throw BusinessException.badRequest("status 仅支持 0 停用 / 1 启用");
        }
        if (status == 0 && platformAdminMapper.countSuperAdminRoleByAdmin(id) > 0) {
            throw BusinessException.conflict("超级管理员不能停用，请先转让超管身份");
        }
        platformAdminMapper.updateAdminStatus(existing.getId(), status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long id, PlatformAdminRoleAssignRequest request) {
        requireAdmin(id);
        if (platformAdminMapper.countSuperAdminRoleByAdmin(id) > 0) {
            throw BusinessException.conflict("超级管理员只能通过转让接口调整角色");
        }
        List<String> roleCodes = normalizeRoleCodes(request.getRoleCodes());
        if (roleCodes.contains(SUPER_ADMIN_ROLE)) {
            throw BusinessException.conflict("超级管理员只能通过转让接口产生");
        }

        List<PlatformRoleEntity> roles = new ArrayList<>();
        for (String roleCode : roleCodes) {
            PlatformRoleEntity role = rbacManageMapper.selectRoleByCode(roleCode);
            if (role == null) {
                throw BusinessException.conflict("角色不存在：" + roleCode);
            }
            if (Integer.valueOf(0).equals(role.getStatus())) {
                throw BusinessException.conflict("角色已停用：" + roleCode);
            }
            roles.add(role);
        }

        platformAdminMapper.deleteAdminRoles(id);
        for (PlatformRoleEntity role : roles) {
            platformAdminMapper.insertAdminRole(id, role.getId(), role.getRoleCode());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transferSuperAdmin(Long id) {
        PlatformAdminEntity target = requireAdmin(id);
        if (target.getStatus() == null || target.getStatus() != 1) {
            throw BusinessException.conflict("目标账号已停用，不能接收超管身份");
        }
        if (platformAdminMapper.countSuperAdminRoleByAdmin(id) > 0) {
            throw BusinessException.conflict("目标账号已是超级管理员");
        }
        PlatformRoleEntity superRole = rbacManageMapper.selectRoleByCode(SUPER_ADMIN_ROLE);
        if (superRole == null) {
            throw BusinessException.conflict("超级管理员角色不存在，请检查初始化数据");
        }
        platformAdminMapper.deleteSuperAdminRole();
        platformAdminMapper.insertAdminRole(id, superRole.getId(), SUPER_ADMIN_ROLE);
    }

    private PlatformAdminEntity requireAdmin(Long id) {
        PlatformAdminEntity admin = platformAdminMapper.selectAdminById(id);
        if (admin == null) {
            throw BusinessException.notFound("平台账号不存在");
        }
        return admin;
    }

    private List<String> normalizeRoleCodes(List<String> roleCodes) {
        if (roleCodes == null) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> distinct = new LinkedHashSet<>();
        for (String roleCode : roleCodes) {
            if (roleCode != null && !roleCode.isBlank()) {
                distinct.add(roleCode.trim().toUpperCase(Locale.ROOT));
            }
        }
        return new ArrayList<>(distinct);
    }

    private PlatformAdminVO toAdminVO(PlatformAdminEntity entity) {
        PlatformAdminVO vo = new PlatformAdminVO();
        vo.setId(entity.getId());
        vo.setUsername(entity.getUsername());
        vo.setRealName(entity.getRealName());
        vo.setEmail(entity.getEmail());
        vo.setPhone(entity.getPhone());
        vo.setStatus(entity.getStatus());
        vo.setLastLoginAt(entity.getLastLoginAt());
        vo.setCreateTime(entity.getCreateTime());
        vo.setRoleCodes(platformAdminMapper.selectRoleCodesByAdmin(entity.getId()));
        vo.setRoleNames(platformAdminMapper.selectRoleNamesByAdmin(entity.getId()));
        return vo;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
