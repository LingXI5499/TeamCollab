package com.teamcollab.service.tenant.impl;

import com.teamcollab.constant.AuthConstant;
import com.teamcollab.context.UserContext;
import com.teamcollab.context.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.teamcollab.dto.InvitationAcceptDTO;
import com.teamcollab.dto.TeamInviteDTO;
import com.teamcollab.dto.TeamMemberStatusDTO;
import com.teamcollab.dto.TeamMemberUpdateDTO;
import com.teamcollab.dto.TeamRoleUpdateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.auth.AuthMapper;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.project.ProjectMemberRoleMapper;
import com.teamcollab.mapper.tenant.TenantInviteMapper;
import com.teamcollab.mapper.tenant.TenantMapper;
import com.teamcollab.mapper.tenant.TenantMemberMapper;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.SysUserEntity;
import com.teamcollab.pojo.entity.TenantEntity;
import com.teamcollab.pojo.entity.TenantInviteEntity;
import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.service.tenant.TenantService;
import com.teamcollab.service.rbac.RbacService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.InvitationPreviewVO;
import com.teamcollab.vo.InvitationVO;
import com.teamcollab.vo.TeamMemberVO;
import com.teamcollab.vo.TeamVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// 团队与成员：席位、邀请、角色、移除
@Service
public class TenantServiceImpl implements TenantService {

    /** 邀请链接有效期 7 天 */
    private static final int INVITE_VALID_DAYS = 7;

    private final TenantMapper tenantMapper;
    private final TenantMemberMapper tenantMemberMapper;
    private final TenantInviteMapper tenantInviteMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectMemberRoleMapper projectMemberRoleMapper;
    private final RbacService rbacService;
    private final AuthMapper authMapper;
    private final PasswordEncoder passwordEncoder;
    private final IdGenerator idGenerator;

    public TenantServiceImpl(TenantMapper tenantMapper,
                             TenantMemberMapper tenantMemberMapper,
                             TenantInviteMapper tenantInviteMapper,
                             ProjectMapper projectMapper,
                             ProjectMemberMapper projectMemberMapper,
                             ProjectMemberRoleMapper projectMemberRoleMapper,
                             RbacService rbacService,
                             AuthMapper authMapper,
                             PasswordEncoder passwordEncoder,
                             IdGenerator idGenerator) {
        this.tenantMapper = tenantMapper;
        this.tenantMemberMapper = tenantMemberMapper;
        this.tenantInviteMapper = tenantInviteMapper;
        this.projectMapper = projectMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.projectMemberRoleMapper = projectMemberRoleMapper;
        this.rbacService = rbacService;
        this.authMapper = authMapper;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
    }

    @Override
    public TeamVO getTeam(Long teamId) {
        TenantEntity tenant = requireTeam(teamId);
        TeamVO vo = new TeamVO();
        vo.setId(tenant.getId());
        vo.setTenantCode(tenant.getTenantCode());
        vo.setTenantName(tenant.getTenantName());
        vo.setLogoUrl(tenant.getLogoUrl());
        vo.setIndustry(tenant.getIndustry());
        vo.setPlanCode(tenant.getPlanCode());
        vo.setSeatLimit(tenant.getSeatLimit());
        vo.setSeatUsed(tenant.getSeatUsed());
        vo.setStatus(tenant.getStatus());
        vo.setOwnerName(tenant.getOwnerName());
        return vo;
    }

    @Override
    public List<TeamMemberVO> listMembers(Long teamId, String keyword) {
        requireTeam(teamId);
        List<TeamMemberVO> members = tenantMemberMapper.selectMemberList(keyword);
        if (members.isEmpty()) {
            return members;
        }
        // 一次性把成员的项目角色查出来，避免逐行查询
        List<Long> memberIds = new ArrayList<>(members.size());
        for (TeamMemberVO member : members) {
            memberIds.add(member.getId());
        }
        List<Map<String, Object>> roleRows = tenantMemberMapper.selectMemberProjectRoles(memberIds);
        Map<Long, List<String>> roleMap = new HashMap<>();
        for (Map<String, Object> row : roleRows) {
            Long memberId = toLong(row.get("memberId"));
            String roleCode = row.get("roleCode") == null ? null : String.valueOf(row.get("roleCode"));
            if (memberId == null || roleCode == null) {
                continue;
            }
            roleMap.computeIfAbsent(memberId, key -> new ArrayList<>()).add(roleCode);
        }
        for (TeamMemberVO member : members) {
            member.setRoles(roleMap.getOrDefault(member.getId(), List.of()));
        }
        return members;
    }

    @Override
    public TeamMemberVO getMember(Long teamId, Long memberId) {
        requireTeam(teamId);
        return tenantMemberMapper.selectMemberList(null).stream()
                .filter(member -> memberId.equals(member.getId()))
                .findFirst()
                .orElseThrow(() -> BusinessException.notFound("成员不存在"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMember(Long teamId, Long memberId, TeamMemberUpdateDTO dto) {
        TenantMemberEntity member = requireMember(teamId, memberId);
        if (dto.getUserName() != null) {
            String userName = dto.getUserName().trim();
            if (userName.isEmpty()) {
                throw BusinessException.badRequest("成员姓名不能为空");
            }
            member.setUserName(userName);
        }
        if (dto.getPhone() != null) {
            member.setPhone(trimToNull(dto.getPhone()));
        }
        if (dto.getDept() != null) {
            member.setDept(trimToNull(dto.getDept()));
        }
        member.setUpdateTime(LocalDateTime.now());
        tenantMemberMapper.updateById(member);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMemberStatus(Long teamId, Long memberId, TeamMemberStatusDTO dto) {
        TenantMemberEntity member = requireMember(teamId, memberId);
        if ("OWNER".equals(member.getTeamRole())) {
            throw BusinessException.forbidden("团队所有者不能被停用");
        }
        String target = dto.getStatus().trim().toUpperCase(java.util.Locale.ROOT);
        String current = member.getSeatStatus();
        if (target.equals(current)) {
            return;
        }
        TenantEntity tenant = requireTeam(teamId);
        if ("DISABLED".equals(target)) {
            int used = tenant.getSeatUsed() == null ? 0 : tenant.getSeatUsed();
            tenant.setSeatUsed(Math.max(0, used - 1));
        } else {
            int limit = tenant.getSeatLimit() == null ? 0 : tenant.getSeatLimit();
            int used = tenant.getSeatUsed() == null ? 0 : tenant.getSeatUsed();
            if (limit > 0 && used >= limit) {
                throw BusinessException.conflict("席位已满，无法启用成员");
            }
            tenant.setSeatUsed(used + 1);
        }
        tenant.setUpdateTime(LocalDateTime.now());
        tenantMapper.updateById(tenant);
        member.setSeatStatus(target);
        member.setUpdateTime(LocalDateTime.now());
        tenantMemberMapper.updateById(member);
    }

    @Override
    @Transactional
    public InvitationVO invite(Long teamId, TeamInviteDTO dto) {
        TenantEntity tenant = requireTeam(teamId);
        int seatLimit = tenant.getSeatLimit() == null ? 0 : tenant.getSeatLimit();
        int seatUsed = tenant.getSeatUsed() == null ? 0 : tenant.getSeatUsed();
        // 待接受邀请也占名额，避免并发邀请把团队撑过 20 席
        long pendingInvites = tenantInviteMapper.selectCount(
                new QueryWrapper<TenantInviteEntity>()
                        .eq("tenant_id", teamId)
                        .eq("status", "PENDING")
                        .gt("expire_time", LocalDateTime.now()));
        if (seatUsed + (int) pendingInvites >= seatLimit) {
            throw BusinessException.conflict("席位已满（" + seatUsed + "/" + seatLimit + "），请先扩容、取消邀请或移除成员");
        }
        TenantInviteEntity invite = new TenantInviteEntity();
        invite.setTenantId(teamId);
        invite.setEmail(dto.getEmail());
        invite.setUserName(dto.getName());
        invite.setTeamRole(isBlank(dto.getTeamRole()) ? "MEMBER" : dto.getTeamRole());
        invite.setInviteCode(nextToken());
        invite.setInviterId(UserContext.tenantMemberId());
        invite.setSource("TEAM");
        invite.setStatus("PENDING");
        invite.setExpireTime(LocalDateTime.now().plusDays(INVITE_VALID_DAYS));
        tenantInviteMapper.insert(invite);
        return toInvitationVO(invite);
    }

    @Override
    public InvitationPreviewVO previewInvitation(String token) {
        TenantInviteEntity invite = tenantInviteMapper.selectByCode(token);
        if (invite == null) {
            throw BusinessException.notFound("邀请不存在");
        }
        TenantEntity tenant = tenantMapper.selectById(invite.getTenantId());
        if (tenant == null) {
            throw BusinessException.notFound("邀请对应的团队不存在");
        }
        boolean expired = invite.getExpireTime() != null && invite.getExpireTime().isBefore(LocalDateTime.now());
        boolean accountExists = !isBlank(invite.getEmail())
                && authMapper.selectUserByAccount(invite.getEmail().trim().toLowerCase(Locale.ROOT)) != null;

        InvitationPreviewVO vo = new InvitationPreviewVO();
        vo.setTenantId(tenant.getId());
        vo.setTenantName(tenant.getTenantName());
        vo.setEmail(invite.getEmail());
        vo.setUserName(invite.getUserName());
        vo.setTeamRole(invite.getTeamRole());
        vo.setStatus(expired && "PENDING".equals(invite.getStatus()) ? "EXPIRED" : invite.getStatus());
        vo.setExpireTime(invite.getExpireTime());
        vo.setAccountExists(accountExists);
        vo.setValid("PENDING".equals(invite.getStatus()) && !expired);
        return vo;
    }

    @Override
    @Transactional
    public InvitationVO acceptInvitation(String token, InvitationAcceptDTO dto) {
        TenantInviteEntity invite = tenantInviteMapper.selectByCode(token);
        if (invite == null) {
            throw BusinessException.notFound("邀请不存在");
        }
        if (!"PENDING".equals(invite.getStatus())) {
            throw BusinessException.conflict("邀请已失效，不能接受");
        }
        if (invite.getExpireTime() != null && invite.getExpireTime().isBefore(LocalDateTime.now())) {
            tenantInviteMapper.markExpired(invite.getId());
            throw BusinessException.conflict("邀请已过期，请联系管理员重发");
        }

        TenantEntity tenant = tenantMapper.selectById(invite.getTenantId());
        if (tenant == null) {
            throw BusinessException.notFound("邀请对应的团队不存在");
        }
        int seatLimit = tenant.getSeatLimit() == null ? 0 : tenant.getSeatLimit();
        int seatUsed = tenant.getSeatUsed() == null ? 0 : tenant.getSeatUsed();
        if (seatLimit > 0 && seatUsed >= seatLimit) {
            throw BusinessException.conflict("团队席位已满，请联系管理员扩容");
        }

        LoginUser loginUser = UserContext.get();
        SysUserEntity user;
        if (loginUser != null) {
            // 平台账号不能借邀请进入租户
            if (!AuthConstant.PRINCIPAL_TENANT.equals(loginUser.getPrincipalType())) {
                throw BusinessException.forbidden("平台账号不能接受团队邀请");
            }
            user = authMapper.selectUserById(loginUser.getPrincipalId());
            if (user == null || user.getStatus() == null || user.getStatus() != 1) {
                throw BusinessException.forbidden("当前账号不可用");
            }
            // 邀请是发给某个邮箱的，登录账号必须与邀请邮箱一致，避免链接被转发后越权
            if (!isBlank(invite.getEmail())
                    && (isBlank(user.getEmail())
                    || !invite.getEmail().trim().equalsIgnoreCase(user.getEmail().trim()))) {
                throw BusinessException.forbidden("邀请邮箱与当前登录账号不一致");
            }
        } else {
            // 匿名接受只允许新账号：已有账号必须登录，不能借邀请链接重置密码
            if (isBlank(invite.getEmail())) {
                throw BusinessException.badRequest("该邀请未指定邮箱，请先登录后接受");
            }
            String email = invite.getEmail().trim().toLowerCase(Locale.ROOT);
            if (authMapper.selectUserByAccount(email) != null) {
                throw BusinessException.conflict("该邮箱已有账号，请先登录后接受邀请");
            }
            if (dto == null || isBlank(dto.getRealName()) || isBlank(dto.getPassword())) {
                throw BusinessException.badRequest("请填写姓名和密码");
            }
            if (!dto.getPassword().matches("^(?=.*[A-Za-z])(?=.*\\d).{8,64}$")) {
                throw BusinessException.badRequest("密码长度需为 8-64 位，且同时包含字母和数字");
            }
            LocalDateTime now = LocalDateTime.now();
            user = new SysUserEntity();
            user.setId(idGenerator.nextId());
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
            user.setRealName(dto.getRealName().trim());
            user.setTwoFactorEnabled(0);
            user.setStatus(1);
            // 邀请链接本身就是邮箱所有权的证明，接受后记为已验证
            user.setEmailVerifiedAt(now);
            user.setCreateTime(now);
            user.setUpdateTime(now);
            user.setIsDeleted(0);
            try {
                authMapper.insertUser(user);
            } catch (DuplicateKeyException e) {
                throw BusinessException.conflict("该邮箱已有账号，请先登录后接受邀请");
            }
        }

        Long userId = user.getId();
        if (tenantMemberMapper.selectByTenantAndUser(invite.getTenantId(), userId) != null) {
            throw BusinessException.conflict("你已经是该团队成员");
        }

        TenantMemberEntity member = new TenantMemberEntity();
        // 主键由后端雪花算法生成，实体为 IdType.INPUT，不依赖数据库自增
        member.setId(idGenerator.nextId());
        member.setTenantId(invite.getTenantId());
        member.setUserId(userId);
        member.setUserName(isBlank(invite.getUserName()) ? user.getRealName() : invite.getUserName());
        member.setEmail(invite.getEmail());
        member.setPhone(user.getPhone());
        member.setTeamRole(isBlank(invite.getTeamRole()) ? "MEMBER" : invite.getTeamRole());
        member.setSeatStatus("ACTIVE");
        LocalDateTime joinedAt = LocalDateTime.now();
        member.setJoinedAt(joinedAt);
        member.setCreateTime(joinedAt);
        member.setUpdateTime(joinedAt);
        member.setIsDeleted(0);
        tenantMemberMapper.insertAcceptedMember(member);

        // 团队角色必须同时落到 tenant_member_role，否则新成员登录后拿不到任何团队权限
        String teamRole = isBlank(invite.getTeamRole()) ? "MEMBER" : invite.getTeamRole();
        Long roleId = tenantMemberMapper.selectRoleIdByCode(invite.getTenantId(), "TENANT_" + teamRole);
        if (roleId != null) {
            tenantMemberMapper.insertMemberRole(invite.getTenantId(), member.getId(), roleId);
        }

        LocalDateTime acceptedTime = LocalDateTime.now();
        // 条件更新 status=PENDING：两个请求同时点接受时只有一个能成功
        if (tenantInviteMapper.markAccepted(invite.getId(), member.getId(), userId, acceptedTime) == 0) {
            throw BusinessException.conflict("邀请已被使用，请刷新后重试");
        }
        invite.setStatus("ACCEPTED");
        invite.setAcceptedTime(acceptedTime);
        invite.setAcceptMemberId(member.getId());
        invite.setAcceptedUserId(userId);

        // 激活即占用一个席位
        tenant.setSeatUsed(seatUsed + 1);
        tenantMapper.updateById(tenant);
        return toInvitationVO(invite);
    }

    @Override
    @Transactional
    public InvitationVO resendInvitation(String token) {
        TenantInviteEntity invite = tenantInviteMapper.selectByCode(token);
        if (invite == null || !UserContext.tenantId().equals(invite.getTenantId())) {
            throw BusinessException.notFound("邀请不存在");
        }
        if (!"PENDING".equals(invite.getStatus())) {
            throw BusinessException.conflict("邀请已失效，不能重发");
        }
        invite.setExpireTime(LocalDateTime.now().plusDays(INVITE_VALID_DAYS));
        tenantInviteMapper.updateById(invite);
        return toInvitationVO(invite);
    }

    @Override
    public List<InvitationVO> listInvitations(Long teamId) {
        requireTeam(teamId);
        List<TenantInviteEntity> invites = tenantInviteMapper.selectList(
                new QueryWrapper<TenantInviteEntity>()
                        .eq("tenant_id", teamId)
                        .in("status", List.of("PENDING", "EXPIRED"))
                        .orderByDesc("create_time"));
        List<InvitationVO> result = new ArrayList<>(invites.size());
        for (TenantInviteEntity invite : invites) {
            result.add(toInvitationVO(invite));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelInvitation(Long teamId, Long invitationId) {
        requireTeam(teamId);
        TenantInviteEntity invite = tenantInviteMapper.selectById(invitationId);
        if (invite == null || !teamId.equals(invite.getTenantId())) {
            throw BusinessException.notFound("邀请不存在");
        }
        if (!"PENDING".equals(invite.getStatus())) {
            throw BusinessException.conflict("邀请已失效，不能取消");
        }
        invite.setStatus("REVOKED");
        invite.setUpdateTime(LocalDateTime.now());
        tenantInviteMapper.updateById(invite);
    }

    @Override
    @Transactional
    public void updateMemberRole(Long teamId, Long memberId, TeamRoleUpdateDTO dto) {
        TenantMemberEntity member = requireMember(teamId, memberId);
        if ("OWNER".equals(member.getTeamRole())) {
            throw BusinessException.forbidden("团队所有者身份不可修改");
        }
        if ("OWNER".equals(dto.getTeamRole())) {
            throw BusinessException.forbidden("不能直接授予团队所有者身份");
        }
        if (!java.util.Set.of("ADMIN", "MEMBER").contains(dto.getTeamRole())) {
            throw BusinessException.badRequest("团队身份只能是 ADMIN 或 MEMBER");
        }
        Long roleId = tenantMemberMapper.selectRoleIdByCode(teamId, "TENANT_" + dto.getTeamRole());
        if (roleId == null) {
            throw BusinessException.badRequest("目标团队角色不存在或已停用");
        }
        member.setTeamRole(dto.getTeamRole());
        tenantMemberMapper.updateById(member);
        // tenant_member 只存展示字段，真正的权限来自 tenant_member_role，两张表必须同步
        tenantMemberMapper.deleteMemberRoles(memberId);
        tenantMemberMapper.insertMemberRole(teamId, memberId, roleId);
        rbacService.bumpRbacVersion(teamId);
    }

    @Override
    @Transactional
    public void removeMember(Long teamId, Long memberId) {
        TenantMemberEntity member = requireMember(teamId, memberId);
        if ("OWNER".equals(member.getTeamRole())) {
            throw BusinessException.forbidden("不能移除团队所有者");
        }
        Long ownerProjectCount = projectMapper.countByOwner(memberId);
        if (ownerProjectCount != null && ownerProjectCount > 0) {
            throw BusinessException.conflict("该成员仍负责 " + ownerProjectCount + " 个进行中的项目，请先转派项目负责人");
        }
        // 其参与的所有项目成员记录置 LEFT，并清空项目角色
        List<ProjectMemberEntity> projectMembers = projectMemberMapper.selectByMember(memberId);
        for (ProjectMemberEntity projectMember : projectMembers) {
            if (!"ACTIVE".equals(projectMember.getJoinStatus())) {
                continue;
            }
            projectMember.setJoinStatus("LEFT");
            projectMember.setLeftAt(LocalDateTime.now());
            projectMemberMapper.updateById(projectMember);
            projectMemberRoleMapper.deleteByProjectAndMember(projectMember.getProjectId(), memberId);
        }
        // 停用成员并释放席位
        member.setSeatStatus("DISABLED");
        tenantMemberMapper.updateById(member);
        TenantEntity tenant = tenantMapper.selectById(teamId);
        if (tenant != null && tenant.getSeatUsed() != null && tenant.getSeatUsed() > 0) {
            tenant.setSeatUsed(tenant.getSeatUsed() - 1);
            tenantMapper.updateById(tenant);
        }
    }

    // 校验当前请求的团队就是本团队，防止跨租户访问
    private TenantEntity requireTeam(Long teamId) {
        Long currentTenantId = UserContext.tenantId();
        if (!currentTenantId.equals(teamId)) {
            throw BusinessException.forbidden("无权访问该团队");
        }
        TenantEntity tenant = tenantMapper.selectById(teamId);
        if (tenant == null) {
            throw BusinessException.notFound("团队不存在");
        }
        return tenant;
    }

    private TenantMemberEntity requireMember(Long teamId, Long memberId) {
        requireTeam(teamId);
        TenantMemberEntity member = tenantMemberMapper.selectById(memberId);
        if (member == null || !teamId.equals(member.getTenantId())) {
            throw BusinessException.notFound("成员不存在");
        }
        return member;
    }

    private InvitationVO toInvitationVO(TenantInviteEntity invite) {
        InvitationVO vo = new InvitationVO();
        vo.setInviteId(invite.getId());
        vo.setToken(invite.getInviteCode());
        vo.setEmail(invite.getEmail());
        vo.setUserName(invite.getUserName());
        vo.setTeamRole(invite.getTeamRole());
        vo.setStatus(invite.getStatus());
        vo.setExpireTime(invite.getExpireTime());
        vo.setInviteUrl("/invite/" + invite.getInviteCode());
        return vo;
    }

    private String nextToken() {
        return "iv_" + UUID.randomUUID().toString().replace("-", "");
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        return Long.valueOf(String.valueOf(value));
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
