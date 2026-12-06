package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.ChannelType;
import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ChatChannelMapper;
import com.teamtask.mapper.ChatChannelMemberMapper;
import com.teamtask.mapper.DepartmentMapper;
import com.teamtask.mapper.NotificationMapper;
import com.teamtask.mapper.PositionMapper;
import com.teamtask.mapper.TenantInviteMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.InviteCreateRequest;
import com.teamtask.pojo.dto.MemberCreateRequest;
import com.teamtask.pojo.dto.MemberUpdateRequest;
import com.teamtask.pojo.dto.PasswordChangeRequest;
import com.teamtask.pojo.entity.ChatChannel;
import com.teamtask.pojo.entity.ChatChannelMember;
import com.teamtask.pojo.entity.Department;
import com.teamtask.pojo.entity.Notification;
import com.teamtask.pojo.entity.Position;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantInvite;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final TenantUserMapper userMapper;
    private final TenantInviteMapper inviteMapper;
    private final DepartmentMapper departmentMapper;
    private final PositionMapper positionMapper;
    private final ChatChannelMapper chatChannelMapper;
    private final ChatChannelMemberMapper chatChannelMemberMapper;
    private final NotificationMapper notificationMapper;
    private final PasswordEncoder passwordEncoder;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public List<TenantUser> list() {
        List<TenantUser> users = userMapper.selectList(new LambdaQueryWrapper<TenantUser>()
                .orderByAsc(TenantUser::getId));
        Map<Long, String> deptNames = departmentMapper.selectList(null).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        Map<Long, String> positionNames = positionMapper.selectList(null).stream()
                .collect(Collectors.toMap(Position::getId, Position::getName));
        users.forEach(u -> {
            u.setDepartmentName(deptNames.get(u.getDepartmentId()));
            u.setPositionName(positionNames.get(u.getPositionId()));
        });
        return users;
    }

    @Transactional(rollbackFor = Exception.class)
    public TenantUser create(MemberCreateRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<TenantUser>()
                .eq(TenantUser::getUsername, request.getUsername()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.DUPLICATE, "用户名已存在");
        }
        Tenant tenant = tenantGuard.currentTenant();
        Long count = userMapper.selectCount(null);
        if (tenant.getSeatLimit() != null && count >= tenant.getSeatLimit()) {
            throw new BusinessException(ResultCode.SEAT_LIMIT);
        }
        TenantUser user = new TenantUser();
        user.setTenantId(TenantContext.requireTenantId());
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setNickname(StringUtils.hasText(request.getNickname())
                ? request.getNickname() : request.getUsername());
        user.setRole(request.getRole() == null ? MemberRole.MEMBER : request.getRole());
        user.setDepartmentId(request.getDepartmentId());
        user.setPositionId(request.getPositionId());
        user.setStatus(1);
        userMapper.insert(user);

        addToTenantChannel(user.getId());
        Notification notification = new Notification();
        notification.setTenantId(TenantContext.requireTenantId());
        notification.setUserId(user.getId());
        notification.setType("SYSTEM");
        notification.setTitle("欢迎加入团队");
        notification.setContent("你的账号已创建，可以开始查看项目与任务。");
        notification.setIsRead(false);
        notificationMapper.insert(notification);
        return user;
    }

    public TenantUser update(Long id, MemberUpdateRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        TenantUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (user.getRole() == MemberRole.OWNER && request.getRole() != null && request.getRole() != MemberRole.OWNER) {
            Long owners = userMapper.selectCount(new LambdaQueryWrapper<TenantUser>()
                    .eq(TenantUser::getRole, MemberRole.OWNER));
            if (owners != null && owners <= 1) {
                throw new BusinessException(ResultCode.STATUS_INVALID, "至少保留一名所有者");
            }
        }
        if (request.getNickname() != null) {
            user.setNickname(request.getNickname());
        }
        if (request.getRole() != null) {
            user.setRole(request.getRole());
        }
        if (request.getDepartmentId() != null) {
            user.setDepartmentId(request.getDepartmentId());
        }
        if (request.getPositionId() != null) {
            user.setPositionId(request.getPositionId());
        }
        if (request.getStatus() != null) {
            if (request.getStatus() == 0 && id.equals(UserContext.userId())) {
                throw new BusinessException(ResultCode.STATUS_INVALID, "不能停用自己");
            }
            user.setStatus(request.getStatus());
        }
        if (StringUtils.hasText(request.getPassword())) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }
        userMapper.updateById(user);
        return user;
    }

    public void disable(Long id) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        if (id.equals(UserContext.userId())) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "不能停用自己");
        }
        TenantUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (user.getRole() == MemberRole.OWNER) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "不能停用所有者");
        }
        user.setStatus(0);
        userMapper.updateById(user);
    }

    public TenantInvite invite(InviteCreateRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        TenantInvite invite = new TenantInvite();
        invite.setTenantId(TenantContext.requireTenantId());
        invite.setCode(UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
        invite.setDepartmentId(request.getDepartmentId());
        invite.setPositionId(request.getPositionId());
        invite.setRole(request.getRole() == null ? MemberRole.MEMBER : request.getRole());
        int days = request.getExpiresInDays() == null ? 7 : request.getExpiresInDays();
        invite.setExpiresAt(LocalDateTime.now().plusDays(days));
        inviteMapper.insert(invite);
        return invite;
    }

    public List<TenantInvite> invites() {
        permissionService.requireTenantAdmin();
        return inviteMapper.selectList(new LambdaQueryWrapper<TenantInvite>()
                .orderByDesc(TenantInvite::getId));
    }

    public void changePassword(PasswordChangeRequest request) {
        TenantUser user = userMapper.selectById(UserContext.userId());
        if (user == null || !passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ResultCode.LOGIN_FAILED, "原密码不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(user);
    }

    private void addToTenantChannel(Long userId) {
        ChatChannel channel = chatChannelMapper.selectOne(new LambdaQueryWrapper<ChatChannel>()
                .eq(ChatChannel::getType, ChannelType.TENANT)
                .last("LIMIT 1"));
        if (channel == null) {
            channel = new ChatChannel();
            channel.setTenantId(TenantContext.requireTenantId());
            channel.setType(ChannelType.TENANT);
            channel.setName("全员群");
            chatChannelMapper.insert(channel);
        }
        Long exists = chatChannelMemberMapper.selectCount(new LambdaQueryWrapper<ChatChannelMember>()
                .eq(ChatChannelMember::getChannelId, channel.getId())
                .eq(ChatChannelMember::getUserId, userId));
        if (exists == null || exists == 0) {
            ChatChannelMember member = new ChatChannelMember();
            member.setTenantId(TenantContext.requireTenantId());
            member.setChannelId(channel.getId());
            member.setUserId(userId);
            member.setLastReadAt(LocalDateTime.now());
            chatChannelMemberMapper.insert(member);
        }
    }
}
