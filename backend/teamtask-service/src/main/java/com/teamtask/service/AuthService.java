package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.LoginUser;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.ChannelType;
import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.enums.UserType;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ChatChannelMapper;
import com.teamtask.mapper.ChatChannelMemberMapper;
import com.teamtask.mapper.LoginLogMapper;
import com.teamtask.mapper.PlatformUserMapper;
import com.teamtask.mapper.TenantInviteMapper;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.LoginRequest;
import com.teamtask.pojo.dto.PlatformLoginRequest;
import com.teamtask.pojo.dto.RegisterRequest;
import com.teamtask.pojo.entity.ChatChannel;
import com.teamtask.pojo.entity.ChatChannelMember;
import com.teamtask.pojo.entity.LoginLog;
import com.teamtask.pojo.entity.PlatformUser;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantInvite;
import com.teamtask.pojo.entity.TenantSubscription;
import com.teamtask.pojo.entity.TenantUser;
import com.teamtask.pojo.vo.LoginVO;
import com.teamtask.security.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final PlatformUserMapper platformUserMapper;
    private final TenantMapper tenantMapper;
    private final TenantUserMapper tenantUserMapper;
    private final TenantInviteMapper tenantInviteMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final ChatChannelMapper chatChannelMapper;
    private final ChatChannelMemberMapper chatChannelMemberMapper;
    private final LoginLogMapper loginLogMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    public LoginVO platformLogin(PlatformLoginRequest request, HttpServletRequest httpRequest) {
        PlatformUser user = TenantContext.ignore(() -> platformUserMapper.selectOne(
                new LambdaQueryWrapper<PlatformUser>().eq(PlatformUser::getUsername, request.getUsername())));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            saveLoginLog(null, null, UserType.PLATFORM, request.getUsername(), httpRequest, false, "账号或密码错误");
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            saveLoginLog(null, user.getId(), UserType.PLATFORM, request.getUsername(), httpRequest, false, "账号已停用");
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }
        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .userType(UserType.PLATFORM)
                .build();
        saveLoginLog(null, user.getId(), UserType.PLATFORM, user.getUsername(), httpRequest, true, "登录成功");
        return LoginVO.builder()
                .token(jwtUtils.generate(loginUser))
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .userType(UserType.PLATFORM)
                .build();
    }

    public LoginVO tenantLogin(LoginRequest request, HttpServletRequest httpRequest) {
        Tenant tenant = TenantContext.ignore(() -> tenantMapper.selectOne(
                new LambdaQueryWrapper<Tenant>().eq(Tenant::getCode, request.getTenantCode())));
        if (tenant == null) {
            saveLoginLog(null, null, UserType.TENANT, request.getUsername(), httpRequest, false, "租户编码不存在");
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        if (tenant.getStatus() == TenantStatus.DISABLED) {
            saveLoginLog(tenant.getId(), null, UserType.TENANT, request.getUsername(), httpRequest, false, "租户已停用");
            throw new BusinessException(ResultCode.TENANT_DISABLED);
        }
        TenantContext.setTenantId(tenant.getId());
        TenantUser user = tenantUserMapper.selectOne(
                new LambdaQueryWrapper<TenantUser>().eq(TenantUser::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            saveLoginLog(tenant.getId(), user == null ? null : user.getId(), UserType.TENANT,
                    request.getUsername(), httpRequest, false, "账号或密码错误");
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            saveLoginLog(tenant.getId(), user.getId(), UserType.TENANT, request.getUsername(), httpRequest, false, "账号已停用");
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }
        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .tenantId(tenant.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .userType(UserType.TENANT)
                .role(user.getRole())
                .build();
        saveLoginLog(tenant.getId(), user.getId(), UserType.TENANT, user.getUsername(), httpRequest, true, "登录成功");
        return buildLoginVO(tenant, user, jwtUtils.generate(loginUser));
    }

    @Transactional(rollbackFor = Exception.class)
    public LoginVO register(RegisterRequest request, HttpServletRequest httpRequest) {
        TenantInvite invite = TenantContext.ignore(() -> tenantInviteMapper.selectOne(
                new LambdaQueryWrapper<TenantInvite>().eq(TenantInvite::getCode, request.getInviteCode())));
        if (invite == null || invite.getUsedBy() != null || invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.INVITE_INVALID);
        }
        Tenant tenant = TenantContext.ignore(() -> tenantMapper.selectById(invite.getTenantId()));
        if (tenant == null || tenant.getStatus() == TenantStatus.DISABLED) {
            throw new BusinessException(ResultCode.TENANT_DISABLED);
        }
        TenantContext.setTenantId(tenant.getId());
        Long exists = tenantUserMapper.selectCount(new LambdaQueryWrapper<TenantUser>()
                .eq(TenantUser::getUsername, request.getUsername()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.DUPLICATE, "用户名已存在");
        }
        Long memberCount = tenantUserMapper.selectCount(null);
        if (tenant.getSeatLimit() != null && memberCount >= tenant.getSeatLimit()) {
            throw new BusinessException(ResultCode.SEAT_LIMIT);
        }
        TenantUser user = new TenantUser();
        user.setTenantId(tenant.getId());
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname() == null || request.getNickname().isBlank()
                ? request.getUsername() : request.getNickname());
        user.setRole(invite.getRole() == null ? MemberRole.MEMBER : invite.getRole());
        user.setDepartmentId(invite.getDepartmentId());
        user.setPositionId(invite.getPositionId());
        user.setStatus(1);
        tenantUserMapper.insert(user);

        invite.setUsedBy(user.getId());
        invite.setUsedAt(LocalDateTime.now());
        tenantInviteMapper.updateById(invite);

        addToTenantChannel(tenant.getId(), user.getId());
        saveLoginLog(tenant.getId(), user.getId(), UserType.TENANT, user.getUsername(), httpRequest, true, "邀请码注册成功");
        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .tenantId(tenant.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .userType(UserType.TENANT)
                .role(user.getRole())
                .build();
        return buildLoginVO(tenant, user, jwtUtils.generate(loginUser));
    }

    public LoginVO me() {
        LoginUser loginUser = UserContext.require();
        if (loginUser.getUserType() == UserType.PLATFORM) {
            PlatformUser user = TenantContext.ignore(() -> platformUserMapper.selectById(loginUser.getUserId()));
            return LoginVO.builder()
                    .userId(loginUser.getUserId())
                    .username(loginUser.getUsername())
                    .nickname(loginUser.getNickname())
                    .userType(UserType.PLATFORM)
                    .build();
        }
        Tenant tenant = TenantContext.ignore(() -> tenantMapper.selectById(loginUser.getTenantId()));
        TenantUser user = tenantUserMapper.selectById(loginUser.getUserId());
        return buildLoginVO(tenant, user, null);
    }

    private LoginVO buildLoginVO(Tenant tenant, TenantUser user, String token) {
        TenantSubscription subscription = subscriptionMapper.selectOne(
                new LambdaQueryWrapper<TenantSubscription>()
                        .eq(TenantSubscription::getTenantId, tenant.getId())
                        .in(TenantSubscription::getStatus, SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)
                        .orderByDesc(TenantSubscription::getId)
                        .last("LIMIT 1"));
        return LoginVO.builder()
                .token(token)
                .userId(user.getId())
                .tenantId(tenant.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .userType(UserType.TENANT)
                .role(user.getRole())
                .tenantCode(tenant.getCode())
                .tenantName(tenant.getName())
                .tenantStatus(tenant.getStatus())
                .subscriptionEndAt(subscription == null ? null : subscription.getEndAt())
                .seatLimit(tenant.getSeatLimit())
                .projectLimit(tenant.getProjectLimit())
                .build();
    }

    private void addToTenantChannel(Long tenantId, Long userId) {
        ChatChannel channel = chatChannelMapper.selectOne(new LambdaQueryWrapper<ChatChannel>()
                .eq(ChatChannel::getType, ChannelType.TENANT)
                .last("LIMIT 1"));
        if (channel == null) {
            channel = new ChatChannel();
            channel.setTenantId(tenantId);
            channel.setType(ChannelType.TENANT);
            channel.setName("全员群");
            chatChannelMapper.insert(channel);
        }
        Long exists = chatChannelMemberMapper.selectCount(new LambdaQueryWrapper<ChatChannelMember>()
                .eq(ChatChannelMember::getChannelId, channel.getId())
                .eq(ChatChannelMember::getUserId, userId));
        if (exists == null || exists == 0) {
            ChatChannelMember member = new ChatChannelMember();
            member.setTenantId(tenantId);
            member.setChannelId(channel.getId());
            member.setUserId(userId);
            member.setLastReadAt(LocalDateTime.now());
            chatChannelMemberMapper.insert(member);
        }
    }

    private void saveLoginLog(Long tenantId, Long userId, UserType userType, String username,
                              HttpServletRequest request, boolean success, String message) {
        LoginLog log = new LoginLog();
        log.setTenantId(tenantId);
        log.setUserId(userId);
        log.setUserType(userType.name());
        log.setUsername(username);
        log.setIp(request == null ? null : request.getRemoteAddr());
        log.setSuccess(success);
        log.setMessage(message);
        log.setCreatedAt(LocalDateTime.now());
        TenantContext.ignore(() -> loginLogMapper.insert(log));
    }
}
