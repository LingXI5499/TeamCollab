package com.teamcollab.service.auth.impl;

import com.teamcollab.constant.AuthConstant;
import com.teamcollab.constant.RedisKeyConstant;
import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TokenPayload;
import com.teamcollab.enums.ResultCode;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.auth.AuthMapper;
import com.teamcollab.mapper.rbac.RbacMapper;
import com.teamcollab.pojo.dto.BindContactRequest;
import com.teamcollab.pojo.dto.ChangePasswordRequest;
import com.teamcollab.pojo.dto.CheckVerificationCodeRequest;
import com.teamcollab.pojo.dto.LoginRequest;
import com.teamcollab.pojo.dto.RefreshTokenRequest;
import com.teamcollab.pojo.dto.RegisterRequest;
import com.teamcollab.pojo.dto.SendVerificationCodeRequest;
import com.teamcollab.pojo.dto.TotpBindRequest;
import com.teamcollab.pojo.entity.LoginLogEntity;
import com.teamcollab.pojo.entity.PlatformAdminEntity;
import com.teamcollab.pojo.entity.SysUserEntity;
import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.pojo.entity.UserSessionEntity;
import com.teamcollab.pojo.entity.VerificationCodeEntity;
import com.teamcollab.pojo.vo.CurrentUserVO;
import com.teamcollab.pojo.vo.LoginResultVO;
import com.teamcollab.pojo.vo.ProjectRoleRowVO;
import com.teamcollab.pojo.vo.ProjectRoleVO;
import com.teamcollab.pojo.vo.SessionVO;
import com.teamcollab.pojo.vo.TeamBriefVO;
import com.teamcollab.pojo.vo.TotpSecretVO;
import com.teamcollab.pojo.vo.UserBriefVO;
import com.teamcollab.pojo.vo.VerificationCodeVO;
import com.teamcollab.service.auth.AuthService;
import com.teamcollab.service.tenant.TenantAccessService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.utils.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

// 认证与账号服务实现：验证码、注册、双 Token 登录、会话跟踪与我的资料
@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private static final int CODE_TTL_SECONDS = 300;
    private static final int CODE_RESEND_SECONDS = 60;
    private static final int CODE_MAX_FAIL = 5;
    private static final int LOGIN_MAX_FAIL = 5;
    private static final Duration LOGIN_FAIL_TTL = Duration.ofMinutes(15);
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final String SCENE_BIND_EMAIL = "BIND_EMAIL";
    private static final String SCENE_BIND_PHONE = "BIND_PHONE";
    private static final int TOTP_SETUP_TTL_SECONDS = 600;

    private final AuthMapper authMapper;
    private final RbacMapper rbacMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final IdGenerator idGenerator;
    private final TenantAccessService tenantAccessService;

    // 本地演示开关：打开后验证码随响应返回，生产必须关闭
    @Value("${teamcollab.auth.expose-code:false}")
    private boolean exposeCode;

    public AuthServiceImpl(AuthMapper authMapper,
                           RbacMapper rbacMapper,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil,
                           StringRedisTemplate redisTemplate,
                           IdGenerator idGenerator,
                           TenantAccessService tenantAccessService) {
        this.authMapper = authMapper;
        this.rbacMapper = rbacMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
        this.idGenerator = idGenerator;
        this.tenantAccessService = tenantAccessService;
    }

    @Override
    public VerificationCodeVO sendVerificationCode(SendVerificationCodeRequest request, String ip) {
        String target = normalizeTarget(request.getTarget(), request.getChannel());
        // 同目标 60 秒限一次，Redis 故障时放行，避免验证码通道被缓存拖垮
        String limitKey = RedisKeyConstant.lock("verification:send:" + request.getScene() + ":" + target);
        if (!tryAcquire(limitKey, Duration.ofSeconds(CODE_RESEND_SECONDS))) {
            throw BusinessException.tooManyRequests("验证码发送过于频繁，请 60 秒后再试");
        }

        String code = randomCode();
        LocalDateTime now = LocalDateTime.now();
        VerificationCodeEntity entity = new VerificationCodeEntity();
        entity.setId(idGenerator.nextId());
        entity.setScene(request.getScene());
        entity.setChannel(request.getChannel());
        entity.setTarget(target);
        entity.setCodeHash(sha256(code));
        entity.setExpireAt(now.plusSeconds(CODE_TTL_SECONDS));
        entity.setSendIp(ip);
        entity.setFailCount(0);
        entity.setCreateTime(now);
        try {
            authMapper.insertVerificationCode(entity);
        } catch (RuntimeException e) {
            // 落库失败要释放限流键，否则用户一分钟内无法重试
            safeDelete(limitKey);
            throw e;
        }

        // 没有接邮件/短信通道，本地把验证码打到日志；生产替换为真实发送器
        log.info("验证码已生成 scene={} target={} code={}", request.getScene(), target, code);

        VerificationCodeVO vo = new VerificationCodeVO();
        vo.setExpiresIn(CODE_TTL_SECONDS);
        vo.setResendAfter(CODE_RESEND_SECONDS);
        if (exposeCode) {
            vo.setDebugCode(code);
        }
        return vo;
    }

    @Override
    public void checkVerificationCode(CheckVerificationCodeRequest request) {
        String target = normalizeTarget(request.getTarget(), null);
        verifyCode(target, request.getScene(), request.getCode(), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserBriefVO register(RegisterRequest request, String ip) {
        String email = blankToNull(request.getEmail());
        String phone = blankToNull(request.getPhone());
        if (email == null && phone == null) {
            throw BusinessException.badRequest("邮箱与手机号至少填写一个");
        }
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
            if (!EMAIL_PATTERN.matcher(email).matches()) {
                throw BusinessException.badRequest("邮箱格式不正确");
            }
        }

        String account = email != null ? email : phone;
        if (authMapper.selectUserByAccount(account) != null
                || (email != null && phone != null && authMapper.selectUserByAccount(phone) != null)) {
            throw BusinessException.conflict("邮箱或手机号已被注册");
        }

        // 注册验证码消费放在重复校验之后，避免被别人用已注册账号消耗验证码
        verifyCode(account, "REGISTER", request.getCode(), true);

        LocalDateTime now = LocalDateTime.now();
        SysUserEntity user = new SysUserEntity();
        user.setId(idGenerator.nextId());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName().trim());
        user.setTwoFactorEnabled(0);
        user.setStatus(1);
        // 只有实际用验证码校验过的目标才算已验证；同时填两个联系方式时只验了主目标
        user.setEmailVerifiedAt(account.equals(email) ? now : null);
        user.setPhoneVerifiedAt(account.equals(phone) ? now : null);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setIsDeleted(0);
        try {
            authMapper.insertUser(user);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("邮箱或手机号已被注册");
        }

        UserBriefVO vo = new UserBriefVO();
        vo.setId(user.getId());
        vo.setName(user.getRealName());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResultVO login(LoginRequest request, String ip, String userAgent) {
        String account = normalizeAccount(request.getAccount());
        if (!"PASSWORD".equalsIgnoreCase(request.getLoginType())) {
            throw BusinessException.badRequest("当前仅支持密码登录");
        }
        checkLoginLock(account);

        if (AuthConstant.PRINCIPAL_PLATFORM.equals(request.getPrincipalType())) {
            PlatformAdminEntity admin = authMapper.selectAdminByAccount(account);
            if (admin == null || admin.getStatus() == null || admin.getStatus() != 1
                    || !passwordEncoder.matches(request.getPassword(), admin.getPassword())) {
                onLoginFail(account, null, admin == null ? null : admin.getId(), null, ip, userAgent, "账号或密码错误");
                throw new BusinessException(ResultCode.UNAUTHORIZED, "账号或密码错误");
            }
            clearLoginFail(account);
            authMapper.updateAdminLastLogin(admin.getId(), LocalDateTime.now());
            writeLoginLog(null, admin.getId(), null, ip, userAgent, "SUCCESS", null);
            return buildLoginResult(AuthConstant.PRINCIPAL_PLATFORM, admin.getId(), null, null,
                    admin.getRealName(), ip, userAgent, Collections.emptyList());
        }

        SysUserEntity user = authMapper.selectUserByAccount(account);
        if (user == null || user.getStatus() == null || user.getStatus() != 1
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            onLoginFail(account, user == null ? null : user.getId(), null, null, ip, userAgent, "账号或密码错误");
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        List<TeamBriefVO> teams = authMapper.selectTeamsByUserId(user.getId());
        // 成员被团队停用后不再出现在 teams 里，必须明确拒绝登录，
        // 否则会得到一个没有租户上下文的“空账号”，前端表现为登录成功但什么都看不到
        if (teams.isEmpty()) {
            TenantMemberEntity membership = authMapper.selectAnyMembershipByUserId(user.getId());
            if (membership != null && "DISABLED".equals(membership.getSeatStatus())) {
                throw BusinessException.forbidden("账号已被团队停用，请联系团队管理员");
            }
        }
        TeamBriefVO selected = selectTeam(teams, request.getTenantId());
        Long tenantId = selected == null ? null : selected.getTenantId();
        Long memberId = selected == null ? null : selected.getMemberId();
        if (request.getTenantId() != null && selected == null) {
            throw BusinessException.forbidden("你不在该团队，或团队已停用");
        }

        clearLoginFail(account);
        LocalDateTime now = LocalDateTime.now();
        authMapper.updateUserLastLogin(user.getId(), now);
        writeLoginLog(user.getId(), null, tenantId, ip, userAgent, "SUCCESS", null);
        return buildLoginResult(AuthConstant.PRINCIPAL_TENANT, user.getId(), tenantId, memberId,
                user.getRealName(), ip, userAgent, teams);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResultVO refresh(RefreshTokenRequest request) {
        TokenPayload payload;
        try {
            payload = jwtUtil.parse(request.getRefreshToken());
        } catch (RuntimeException e) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "refreshToken 无效或已过期");
        }
        if (!AuthConstant.TOKEN_REFRESH.equals(payload.getTokenType()) || payload.getSessionId() == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "refreshToken 类型不正确");
        }

        UserSessionEntity session = authMapper.selectSessionBySessionId(payload.getSessionId());
        if (session == null
                || !session.getPrincipalType().equals(payload.getPrincipalType())
                || !session.getPrincipalId().equals(payload.getSubjectId())
                || !AuthConstant.SESSION_ACTIVE.equals(session.getStatus())
                || session.getExpiresAt() == null
                || session.getExpiresAt().isBefore(LocalDateTime.now())
                || !sha256(request.getRefreshToken()).equals(session.getRefreshHash())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录已过期，请重新登录");
        }

        String userName;
        List<TeamBriefVO> teams = Collections.emptyList();
        if (AuthConstant.PRINCIPAL_PLATFORM.equals(payload.getPrincipalType())) {
            PlatformAdminEntity admin = authMapper.selectAdminById(payload.getSubjectId());
            if (admin == null || admin.getStatus() == null || admin.getStatus() != 1) {
                revokeSessionInternal(session.getSessionId(), session.getPrincipalType(), session.getPrincipalId());
                throw new BusinessException(ResultCode.UNAUTHORIZED, "账号已停用");
            }
            userName = admin.getRealName();
        } else {
            SysUserEntity user = authMapper.selectUserById(payload.getSubjectId());
            if (user == null || user.getStatus() == null || user.getStatus() != 1) {
                revokeSessionInternal(session.getSessionId(), session.getPrincipalType(), session.getPrincipalId());
                throw new BusinessException(ResultCode.UNAUTHORIZED, "账号已停用");
            }
            if (payload.getTenantId() != null) {
                TenantMemberEntity member = authMapper.selectMemberByUserAndTenant(
                        payload.getTenantId(), user.getId());
                if (member == null) {
                    revokeSessionInternal(session.getSessionId(), session.getPrincipalType(), session.getPrincipalId());
                    throw new BusinessException(ResultCode.UNAUTHORIZED, "你已被移出该团队");
                }
            }
            teams = authMapper.selectTeamsByUserId(user.getId());
            userName = user.getRealName();
        }

        // 刷新时轮换 refresh token，旧 refresh 立即失效
        TokenPayload newPayload = copyPayload(payload);
        newPayload.setJwtId(null);
        String newRefresh = jwtUtil.createRefreshToken(newPayload);
        LocalDateTime now = LocalDateTime.now();
        authMapper.updateSessionRefreshHash(session.getSessionId(), sha256(newRefresh),
                now.plusSeconds(jwtUtil.refreshTtlSeconds()), now);
        authMapper.touchSession(session.getSessionId(), now);

        TokenPayload accessPayload = copyPayload(payload);
        accessPayload.setJwtId(null);
        String access = jwtUtil.createAccessToken(accessPayload);

        LoginResultVO result = new LoginResultVO();
        result.setAccessToken(access);
        result.setRefreshToken(newRefresh);
        result.setExpiresIn(jwtUtil.accessTtlSeconds());
        UserBriefVO userBrief = new UserBriefVO();
        userBrief.setId(payload.getSubjectId());
        userBrief.setName(userName);
        if (payload.getTenantId() != null) {
            for (TeamBriefVO team : teams) {
                if (payload.getTenantId().equals(team.getTenantId())) {
                    userBrief.setTeamRole(team.getTeamRole());
                    break;
                }
            }
        }
        result.setUser(userBrief);
        result.setTeams(teams);
        return result;
    }

    @Override
    public void logout(LoginUser current) {
        if (current == null || current.getSessionId() == null) {
            return;
        }
        revokeSessionInternal(current.getSessionId(), current.getPrincipalType(), current.getPrincipalId());
    }

    @Override
    public List<SessionVO> listSessions(LoginUser current) {
        List<UserSessionEntity> sessions = authMapper.selectSessionsByPrincipal(
                current.getPrincipalType(), current.getPrincipalId());
        LocalDateTime now = LocalDateTime.now();
        List<SessionVO> result = new ArrayList<>();
        for (UserSessionEntity session : sessions) {
            if (!AuthConstant.SESSION_ACTIVE.equals(session.getStatus())
                    || session.getExpiresAt() == null
                    || session.getExpiresAt().isBefore(now)) {
                continue;
            }
            SessionVO vo = new SessionVO();
            vo.setSessionId(session.getSessionId());
            vo.setTenantId(session.getTenantId());
            vo.setLoginType(session.getLoginType());
            vo.setIp(session.getIp());
            vo.setUserAgent(session.getUserAgent());
            vo.setDevice(session.getDevice());
            vo.setLastActiveAt(session.getLastActiveAt());
            vo.setCreateTime(session.getCreateTime());
            vo.setStatus(session.getStatus());
            vo.setCurrent(session.getSessionId().equals(current.getSessionId()));
            result.add(vo);
        }
        return result;
    }

    @Override
    public void revokeSession(LoginUser current, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw BusinessException.badRequest("sessionId 不能为空");
        }
        String target = "current".equals(sessionId) ? current.getSessionId() : sessionId;
        if (target == null) {
            return;
        }
        UserSessionEntity session = authMapper.selectSessionBySessionId(target);
        if (session == null
                || !current.getPrincipalType().equals(session.getPrincipalType())
                || !current.getPrincipalId().equals(session.getPrincipalId())) {
            // 不区分"不存在"和"不属于你"，避免探测别人的会话
            throw BusinessException.forbidden("无权限");
        }
        revokeSessionInternal(target, current.getPrincipalType(), current.getPrincipalId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(LoginUser current, ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getNewPassword().trim())) {
            throw BusinessException.badRequest("新密码前后不能带空格");
        }
        LocalDateTime now = LocalDateTime.now();
        if (AuthConstant.PRINCIPAL_PLATFORM.equals(current.getPrincipalType())) {
            PlatformAdminEntity admin = authMapper.selectAdminById(current.getPrincipalId());
            if (admin == null || !passwordEncoder.matches(request.getOldPassword(), admin.getPassword())) {
                throw BusinessException.badRequest("原密码不正确");
            }
            authMapper.updateAdminPassword(admin.getId(), passwordEncoder.encode(request.getNewPassword()), now);
        } else {
            SysUserEntity user = authMapper.selectUserById(current.getPrincipalId());
            if (user == null || !passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
                throw BusinessException.badRequest("原密码不正确");
            }
            authMapper.updateUserPassword(user.getId(), passwordEncoder.encode(request.getNewPassword()), now);
        }
        // 改密后只保留当前设备，其他会话强制下线
        authMapper.revokeOtherSessions(current.getSessionId(), current.getPrincipalType(),
                current.getPrincipalId(), now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindContact(LoginUser current, BindContactRequest request) {
        String email = blankToNull(request.getEmail());
        String phone = blankToNull(request.getPhone());
        if ((email == null) == (phone == null)) {
            throw BusinessException.badRequest("邮箱与手机号必须且只能填写一个");
        }

        SysUserEntity user = requireTenantUser(current);
        LocalDateTime now = LocalDateTime.now();
        String target;
        String scene;
        LocalDateTime emailVerifiedAt = null;
        LocalDateTime phoneVerifiedAt = null;

        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
            if (!EMAIL_PATTERN.matcher(email).matches()) {
                throw BusinessException.badRequest("邮箱格式不正确");
            }
            target = email;
            scene = SCENE_BIND_EMAIL;
            emailVerifiedAt = now;
        } else {
            if (!PHONE_PATTERN.matcher(phone).matches()) {
                throw BusinessException.badRequest("手机号格式不正确");
            }
            target = phone;
            scene = SCENE_BIND_PHONE;
            phoneVerifiedAt = now;
        }

        // 先查占用再消费验证码，避免被别人用已绑定目标消耗验证码
        SysUserEntity owner = authMapper.selectUserByAccount(target);
        if (owner != null && !owner.getId().equals(user.getId())) {
            throw BusinessException.conflict("该邮箱或手机号已被其他账号使用");
        }
        verifyCode(target, scene, request.getCode(), true);

        try {
            authMapper.updateUserContact(user.getId(), email, phone, emailVerifiedAt, phoneVerifiedAt, now);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("该邮箱已被其他账号使用");
        }
    }

    @Override
    public TotpSecretVO createTotpSecret(LoginUser current) {
        SysUserEntity user = requireTenantUser(current);
        String secret = generateTotpSecret();
        String account = user.getEmail() != null && !user.getEmail().isBlank()
                ? user.getEmail() : user.getPhone();
        String issuer = "TeamCollab";
        String otpauthUrl = "otpauth://totp/"
                + URLEncoder.encode(issuer + ":" + account, StandardCharsets.UTF_8)
                + "?secret=" + secret
                + "&issuer=" + URLEncoder.encode(issuer, StandardCharsets.UTF_8)
                + "&algorithm=SHA1&digits=6&period=30";

        // 密钥先放 Redis 十分钟，验证通过后才落库，避免用户扫了没确认留下脏密钥
        redisTemplate.opsForValue().set(totpSetupKey(user.getId()), secret,
                Duration.ofSeconds(TOTP_SETUP_TTL_SECONDS));

        TotpSecretVO vo = new TotpSecretVO();
        vo.setSecret(secret);
        vo.setOtpauthUrl(otpauthUrl);
        vo.setExpiresIn(TOTP_SETUP_TTL_SECONDS);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindTotp(LoginUser current, TotpBindRequest request) {
        SysUserEntity user = requireTenantUser(current);
        String key = totpSetupKey(user.getId());
        String secret;
        try {
            secret = redisTemplate.opsForValue().get(key);
        } catch (RuntimeException e) {
            throw BusinessException.badRequest("双因子配置暂不可用，请稍后重试");
        }
        if (secret == null) {
            throw BusinessException.badRequest("密钥已过期，请重新生成");
        }
        if (!verifyTotp(secret, request.getCode())) {
            throw BusinessException.badRequest("动态验证码不正确");
        }
        authMapper.updateUserTotp(user.getId(), secret, LocalDateTime.now());
        redisTemplate.delete(key);
    }

    @Override
    public CurrentUserVO currentUser(LoginUser current) {
        CurrentUserVO vo = new CurrentUserVO();
        vo.setPrincipalType(current.getPrincipalType());
        vo.setTenantId(current.getTenantId());
        vo.setTenantMemberId(current.getTenantMemberId());
        vo.setTeamRole(normalizeTeamRole(current.getTenantRole()));
        if (AuthConstant.PRINCIPAL_PLATFORM.equals(current.getPrincipalType())) {
            PlatformAdminEntity admin = authMapper.selectAdminById(current.getPrincipalId());
            if (admin == null) {
                throw BusinessException.notFound("平台账号不存在");
            }
            vo.setId(admin.getId());
            vo.setName(admin.getRealName());
            vo.setEmail(admin.getEmail());
            vo.setPhone(admin.getPhone());
            return vo;
        }

        SysUserEntity user = authMapper.selectUserById(current.getPrincipalId());
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        vo.setId(user.getId());
        vo.setName(user.getRealName());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setAvatar(user.getAvatarUrl());
        vo.setEmailVerified(user.getEmailVerifiedAt() != null);
        vo.setPhoneVerified(user.getPhoneVerifiedAt() != null);
        vo.setTwoFactorEnabled(Integer.valueOf(1).equals(user.getTwoFactorEnabled()));

        TenantMemberEntity member = current.getTenantId() == null ? null
                : authMapper.selectMemberByUserAndTenant(current.getTenantId(), user.getId());
        if (member != null) {
            vo.setTeamRole(normalizeTeamRole(member.getTeamRole()));
            vo.setProjectRoles(loadProjectRoles(member.getId()));
            for (TeamBriefVO team : authMapper.selectTeamsByUserId(user.getId())) {
                if (team.getTenantId().equals(current.getTenantId())) {
                    vo.setTenantName(team.getName());
                    break;
                }
            }
        }
        if (current.getTenantId() != null) {
            vo.setTenantAccess(tenantAccessService.evaluate(current.getTenantId()));
        }
        return vo;
    }

    @Override
    public List<TeamBriefVO> myTeams(LoginUser current) {
        if (AuthConstant.PRINCIPAL_PLATFORM.equals(current.getPrincipalType())) {
            return Collections.emptyList();
        }
        return authMapper.selectTeamsByUserId(current.getPrincipalId());
    }

    private LoginResultVO buildLoginResult(String principalType, Long principalId, Long tenantId,
                                            Long memberId, String userName, String ip, String userAgent,
                                            List<TeamBriefVO> teams) {
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        TokenPayload payload = new TokenPayload();
        payload.setSubjectId(principalId);
        payload.setPrincipalType(principalType);
        payload.setTenantId(tenantId);
        payload.setTenantMemberId(memberId);
        payload.setUserName(userName);
        payload.setSessionId(sessionId);

        String refreshToken = jwtUtil.createRefreshToken(payload);
        LocalDateTime now = LocalDateTime.now();
        UserSessionEntity session = new UserSessionEntity();
        session.setId(idGenerator.nextId());
        session.setPrincipalType(principalType);
        session.setPrincipalId(principalId);
        session.setTenantId(tenantId);
        session.setSessionId(sessionId);
        session.setRefreshHash(sha256(refreshToken));
        session.setLoginType("PASSWORD");
        session.setIp(truncate(ip, 64));
        session.setUserAgent(truncate(userAgent, 255));
        session.setDevice(detectDevice(userAgent));
        session.setLastActiveAt(now);
        session.setExpiresAt(now.plusSeconds(jwtUtil.refreshTtlSeconds()));
        session.setStatus(AuthConstant.SESSION_ACTIVE);
        session.setCreateTime(now);
        authMapper.insertSession(session);

        TokenPayload accessPayload = copyPayload(payload);
        accessPayload.setJwtId(null);

        LoginResultVO result = new LoginResultVO();
        result.setAccessToken(jwtUtil.createAccessToken(accessPayload));
        result.setRefreshToken(refreshToken);
        result.setExpiresIn(jwtUtil.accessTtlSeconds());

        UserBriefVO user = new UserBriefVO();
        user.setId(principalId);
        user.setName(userName);
        if (memberId != null) {
            for (TeamBriefVO team : teams) {
                if (memberId.equals(team.getMemberId())) {
                    user.setTeamRole(team.getTeamRole());
                    break;
                }
            }
        }
        result.setUser(user);
        result.setTeams(teams);
        return result;
    }

    private TeamBriefVO selectTeam(List<TeamBriefVO> teams, Long tenantId) {
        if (teams == null || teams.isEmpty()) {
            return null;
        }
        if (tenantId == null) {
            return teams.get(0);
        }
        for (TeamBriefVO team : teams) {
            if (tenantId.equals(team.getTenantId())) {
                return team;
            }
        }
        return null;
    }

    private void verifyCode(String target, String scene, String rawCode, boolean consume) {
        VerificationCodeEntity code = authMapper.selectLatestCode(target, scene);
        LocalDateTime now = LocalDateTime.now();
        if (code == null || code.getUsedAt() != null || code.getExpireAt().isBefore(now)) {
            throw BusinessException.badRequest("验证码已过期，请重新获取");
        }
        if (code.getFailCount() != null && code.getFailCount() >= CODE_MAX_FAIL) {
            throw BusinessException.tooManyRequests("验证码错误次数过多，请重新获取");
        }
        if (!sha256(rawCode).equals(code.getCodeHash())) {
            authMapper.incrementCodeFailCount(code.getId());
            throw BusinessException.badRequest("验证码不正确");
        }
        if (consume) {
            int updated = authMapper.markCodeUsed(code.getId(), now);
            if (updated == 0) {
                throw BusinessException.conflict("验证码已被使用，请重新获取");
            }
        }
    }

    private void revokeSessionInternal(String sessionId, String principalType, Long principalId) {
        if (sessionId == null) {
            return;
        }
        authMapper.revokeSession(sessionId, principalType, principalId, LocalDateTime.now());
    }

    private List<ProjectRoleVO> loadProjectRoles(Long memberId) {
        List<ProjectRoleRowVO> rows = rbacMapper.selectProjectRolesByMember(memberId);
        Map<Long, ProjectRoleVO> grouped = new LinkedHashMap<>();
        for (ProjectRoleRowVO row : rows) {
            ProjectRoleVO vo = grouped.computeIfAbsent(row.getProjectId(), key -> {
                ProjectRoleVO item = new ProjectRoleVO();
                item.setProjectId(row.getProjectId());
                item.setProjectName(row.getProjectName());
                item.setRoles(new ArrayList<>());
                return item;
            });
            vo.getRoles().add(row.getRoleCode());
        }
        return new ArrayList<>(grouped.values());
    }

    private TokenPayload copyPayload(TokenPayload source) {
        TokenPayload target = new TokenPayload();
        target.setSubjectId(source.getSubjectId());
        target.setPrincipalType(source.getPrincipalType());
        target.setTenantId(source.getTenantId());
        target.setTenantMemberId(source.getTenantMemberId());
        target.setUserName(source.getUserName());
        target.setSessionId(source.getSessionId());
        target.setJwtId(source.getJwtId());
        return target;
    }

    private void checkLoginLock(String account) {
        try {
            String value = redisTemplate.opsForValue().get(RedisKeyConstant.loginFail(account));
            if (value != null && Integer.parseInt(value) >= LOGIN_MAX_FAIL) {
                throw BusinessException.tooManyRequests("登录失败次数过多，请 15 分钟后再试");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            // Redis 故障不阻断登录，数据库仍是最终真相
            log.warn("读取登录失败次数失败，降级放行 account={}", account);
        }
    }

    private void onLoginFail(String account, Long userId, Long adminId, Long tenantId,
                             String ip, String userAgent, String reason) {
        try {
            Long count = redisTemplate.opsForValue().increment(RedisKeyConstant.loginFail(account));
            if (count != null && count == 1) {
                redisTemplate.expire(RedisKeyConstant.loginFail(account), LOGIN_FAIL_TTL);
            }
        } catch (RuntimeException e) {
            log.warn("写入登录失败次数失败 account={}", account);
        }
        writeLoginLog(userId, adminId, tenantId, ip, userAgent, "FAIL", reason);
    }

    private void clearLoginFail(String account) {
        try {
            redisTemplate.delete(RedisKeyConstant.loginFail(account));
        } catch (RuntimeException e) {
            log.warn("清理登录失败次数失败 account={}", account);
        }
    }

    private void writeLoginLog(Long userId, Long adminId, Long tenantId, String ip,
                               String userAgent, String result, String reason) {
        try {
            LoginLogEntity logEntity = new LoginLogEntity();
            logEntity.setId(idGenerator.nextId());
            logEntity.setUserId(userId);
            logEntity.setAdminId(adminId);
            logEntity.setTenantId(tenantId);
            logEntity.setLoginType("PASSWORD");
            logEntity.setResult(result);
            logEntity.setIp(truncate(ip, 64));
            logEntity.setUserAgent(truncate(userAgent, 255));
            logEntity.setFailReason(reason);
            logEntity.setCreateTime(LocalDateTime.now());
            authMapper.insertLoginLog(logEntity);
        } catch (RuntimeException e) {
            // 审计日志失败不能影响主流程
            log.warn("写入登录日志失败 userId={} adminId={}", userId, adminId);
        }
    }

    private boolean tryAcquire(String key, Duration ttl) {
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, "1", ttl);
            return Boolean.TRUE.equals(acquired);
        } catch (RuntimeException e) {
            log.warn("Redis 限流不可用，降级放行 key={}", key);
            return true;
        }
    }

    private void safeDelete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (RuntimeException e) {
            log.warn("释放限流键失败 key={}", key);
        }
    }

    private String normalizeTarget(String target, String channel) {
        if (target == null || target.isBlank()) {
            throw BusinessException.badRequest("邮箱或手机号不能为空");
        }
        String value = target.trim();
        String finalChannel = channel;
        if (finalChannel == null) {
            finalChannel = value.contains("@") ? "EMAIL" : "SMS";
        }
        if ("EMAIL".equals(finalChannel)) {
            value = value.toLowerCase(Locale.ROOT);
            if (!EMAIL_PATTERN.matcher(value).matches()) {
                throw BusinessException.badRequest("邮箱格式不正确");
            }
        } else if ("SMS".equals(finalChannel)) {
            if (!PHONE_PATTERN.matcher(value).matches()) {
                throw BusinessException.badRequest("手机号格式不正确");
            }
        } else {
            throw BusinessException.badRequest("发送渠道仅支持 EMAIL 或 SMS");
        }
        return value;
    }

    private String normalizeAccount(String account) {
        if (account == null || account.isBlank()) {
            throw BusinessException.badRequest("账号不能为空");
        }
        String value = account.trim();
        return value.contains("@") ? value.toLowerCase(Locale.ROOT) : value;
    }

    private String randomCode() {
        int value = new SecureRandom().nextInt(1_000_000);
        return String.format("%06d", value);
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    private String detectDevice(String userAgent) {
        if (userAgent == null) {
            return "UNKNOWN";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("micromessenger")) {
            return "WECHAT";
        }
        if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
            return "MOBILE";
        }
        return "PC";
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private SysUserEntity requireTenantUser(LoginUser current) {
        if (!AuthConstant.PRINCIPAL_TENANT.equals(current.getPrincipalType())) {
            throw BusinessException.badRequest("平台账号不支持该操作");
        }
        SysUserEntity user = authMapper.selectUserById(current.getPrincipalId());
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        return user;
    }

    private String totpSetupKey(Long userId) {
        return RedisKeyConstant.lock("totp:setup:" + userId);
    }

    private String generateTotpSecret() {
        byte[] bytes = new byte[20];
        new SecureRandom().nextBytes(bytes);
        return base32Encode(bytes);
    }

    private String base32Encode(byte[] data) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xff);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                sb.append(BASE32_ALPHABET.charAt((buffer >> (bitsLeft - 5)) & 0x1f));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            sb.append(BASE32_ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1f));
        }
        return sb.toString();
    }

    private byte[] base32Decode(String secret) {
        String normalized = secret.replace("=", "").toUpperCase(Locale.ROOT);
        int buffer = 0;
        int bitsLeft = 0;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < normalized.length(); i++) {
            int value = BASE32_ALPHABET.indexOf(normalized.charAt(i));
            if (value < 0) {
                continue;
            }
            buffer = (buffer << 5) | value;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out.write((buffer >> (bitsLeft - 8)) & 0xff);
                bitsLeft -= 8;
            }
        }
        return out.toByteArray();
    }

    private boolean verifyTotp(String secret, String code) {
        if (code == null || !code.trim().matches("\\d{6}")) {
            return false;
        }
        String input = code.trim();
        long counter = System.currentTimeMillis() / 1000L / 30L;
        // 允许前后各一个时间窗，容忍客户端时钟偏差
        for (long offset = -1; offset <= 1; offset++) {
            if (totpCode(secret, counter + offset).equals(input)) {
                return true;
            }
        }
        return false;
    }

    private String totpCode(String secret, long counter) {
        try {
            byte[] key = base32Decode(secret);
            byte[] data = new byte[8];
            long value = counter;
            for (int i = 7; i >= 0; i--) {
                data[i] = (byte) (value & 0xff);
                value >>= 8;
            }
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(data);
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);
            return String.format("%06d", binary % 1_000_000);
        } catch (Exception e) {
            throw new IllegalStateException("生成 TOTP 动态码失败", e);
        }
    }

    // 团队身份只允许 OWNER / MEMBER；历史 VIEWER、ADMIN 统一收敛为 MEMBER
    private static String normalizeTeamRole(String teamRole) {
        if ("OWNER".equals(teamRole) || "TENANT_OWNER".equals(teamRole)) {
            return "OWNER";
        }
        return "MEMBER";
    }
}
