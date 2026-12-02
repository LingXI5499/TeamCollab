package com.teamcollab.service.tenant.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.context.LoginUser;
import com.teamcollab.dto.TeamInviteDTO;
import com.teamcollab.dto.TeamRoleUpdateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.project.ProjectMemberRoleMapper;
import com.teamcollab.mapper.tenant.TenantInviteMapper;
import com.teamcollab.mapper.tenant.TenantMapper;
import com.teamcollab.mapper.tenant.TenantMemberMapper;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.TenantEntity;
import com.teamcollab.pojo.entity.TenantInviteEntity;
import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.service.tenant.TenantService;
import com.teamcollab.service.rbac.RbacService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.InvitationVO;
import com.teamcollab.vo.TeamMemberVO;
import com.teamcollab.vo.TeamVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
    private final IdGenerator idGenerator;

    public TenantServiceImpl(TenantMapper tenantMapper,
                             TenantMemberMapper tenantMemberMapper,
                             TenantInviteMapper tenantInviteMapper,
                             ProjectMapper projectMapper,
                             ProjectMemberMapper projectMemberMapper,
                             ProjectMemberRoleMapper projectMemberRoleMapper,
                             RbacService rbacService,
                             IdGenerator idGenerator) {
        this.tenantMapper = tenantMapper;
        this.tenantMemberMapper = tenantMemberMapper;
        this.tenantInviteMapper = tenantInviteMapper;
        this.projectMapper = projectMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.projectMemberRoleMapper = projectMemberRoleMapper;
        this.rbacService = rbacService;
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
    @Transactional
    public InvitationVO invite(Long teamId, TeamInviteDTO dto) {
        TenantEntity tenant = requireTeam(teamId);
        int seatLimit = tenant.getSeatLimit() == null ? 0 : tenant.getSeatLimit();
        int seatUsed = tenant.getSeatUsed() == null ? 0 : tenant.getSeatUsed();
        // 只有真正占用的席位（已激活成员）计入，待接受邀请不占
        if (seatUsed >= seatLimit) {
            throw BusinessException.conflict("席位已满（" + seatUsed + "/" + seatLimit + "），请先扩容或移除成员");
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
    @Transactional
    public InvitationVO acceptInvitation(String token) {
        TenantInviteEntity invite = tenantInviteMapper.selectByCode(token);
        if (invite == null) {
            throw BusinessException.notFound("邀请不存在");
        }
        if (!"PENDING".equals(invite.getStatus())) {
            throw BusinessException.conflict("邀请已失效，不能接受");
        }
        if (invite.getExpireTime() != null && invite.getExpireTime().isBefore(LocalDateTime.now())) {
            invite.setStatus("EXPIRED");
            tenantInviteMapper.updateById(invite);
            throw BusinessException.conflict("邀请已过期，请联系管理员重发");
        }
        LoginUser loginUser = UserContext.require();
        Long userId = loginUser.getPrincipalId();
        // 已在当前团队里则无需再接受
        if (tenantMemberMapper.selectByUserId(userId) != null) {
            throw BusinessException.conflict("你已经是该团队成员");
        }
        TenantMemberEntity member = new TenantMemberEntity();
        // 主键由后端雪花算法生成，实体为 IdType.INPUT，不依赖数据库自增
        member.setId(idGenerator.nextId());
        member.setTenantId(invite.getTenantId());
        member.setUserId(userId);
        member.setUserName(isBlank(invite.getUserName()) ? loginUser.getUserName() : invite.getUserName());
        member.setEmail(invite.getEmail());
        member.setTeamRole(isBlank(invite.getTeamRole()) ? "MEMBER" : invite.getTeamRole());
        member.setSeatStatus("ACTIVE");
        member.setJoinedAt(LocalDateTime.now());
        tenantMemberMapper.insert(member);

        // 团队角色必须同时落到 tenant_member_role，否则新成员登录后拿不到任何团队权限
        String teamRole = isBlank(invite.getTeamRole()) ? "MEMBER" : invite.getTeamRole();
        Long roleId = tenantMemberMapper.selectRoleIdByCode(invite.getTenantId(), "TENANT_" + teamRole);
        if (roleId != null) {
            tenantMemberMapper.insertMemberRole(invite.getTenantId(), member.getId(), roleId);
        }

        invite.setStatus("ACCEPTED");
        invite.setAcceptedTime(LocalDateTime.now());
        invite.setAcceptMemberId(member.getId());
        invite.setAcceptedUserId(userId);
        tenantInviteMapper.updateById(invite);

        // 激活即占用一个席位
        TenantEntity tenant = tenantMapper.selectById(invite.getTenantId());
        if (tenant != null) {
            tenant.setSeatUsed((tenant.getSeatUsed() == null ? 0 : tenant.getSeatUsed()) + 1);
            tenantMapper.updateById(tenant);
        }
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
        vo.setTeamRole(invite.getTeamRole());
        vo.setExpireTime(invite.getExpireTime());
        vo.setInviteUrl("https://app.teamcollab.cn/invite/" + invite.getInviteCode());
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
}
