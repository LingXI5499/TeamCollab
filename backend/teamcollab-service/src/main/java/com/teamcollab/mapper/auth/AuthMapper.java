package com.teamcollab.mapper.auth;

import com.teamcollab.pojo.entity.LoginLogEntity;
import com.teamcollab.pojo.entity.PlatformAdminEntity;
import com.teamcollab.pojo.entity.SysUserEntity;
import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.pojo.entity.UserSessionEntity;
import com.teamcollab.pojo.entity.VerificationCodeEntity;
import com.teamcollab.pojo.vo.TeamBriefVO;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 认证与账号相关的 SQL 出口；复杂查询写在 resources/mapper/auth/AuthMapper.xml
@Mapper
public interface AuthMapper {

    SysUserEntity selectUserByAccount(@Param("account") String account);

    SysUserEntity selectUserById(@Param("id") Long id);

    PlatformAdminEntity selectAdminByAccount(@Param("account") String account);

    PlatformAdminEntity selectAdminById(@Param("id") Long id);

    // 登录时还没有租户上下文，且这两条查询都显式带了用户/租户条件，必须绕开自动租户过滤
    @InterceptorIgnore(tenantLine = "true")
    TenantMemberEntity selectMemberByUserAndTenant(@Param("tenantId") Long tenantId,
                                                   @Param("userId") Long userId);

    @InterceptorIgnore(tenantLine = "true")
    List<TeamBriefVO> selectTeamsByUserId(@Param("userId") Long userId);

    // 登录时判断是否存在被团队停用的成员关系：有成员关系但没有任何可用团队时要明确拒绝
    @InterceptorIgnore(tenantLine = "true")
    TenantMemberEntity selectAnyMembershipByUserId(@Param("userId") Long userId);

    int insertUser(SysUserEntity user);

    int insertSession(UserSessionEntity session);

    UserSessionEntity selectSessionBySessionId(@Param("sessionId") String sessionId);

    List<UserSessionEntity> selectSessionsByPrincipal(@Param("principalType") String principalType,
                                                      @Param("principalId") Long principalId);

    int revokeSession(@Param("sessionId") String sessionId,
                      @Param("principalType") String principalType,
                      @Param("principalId") Long principalId,
                      @Param("now") LocalDateTime now);

    int revokeOtherSessions(@Param("currentSessionId") String currentSessionId,
                            @Param("principalType") String principalType,
                            @Param("principalId") Long principalId,
                            @Param("now") LocalDateTime now);

    int touchSession(@Param("sessionId") String sessionId, @Param("now") LocalDateTime now);

    int updateSessionRefreshHash(@Param("sessionId") String sessionId,
                                 @Param("refreshHash") String refreshHash,
                                 @Param("expiresAt") LocalDateTime expiresAt,
                                 @Param("now") LocalDateTime now);

    int updateUserLastLogin(@Param("id") Long id, @Param("now") LocalDateTime now);

    int updateAdminLastLogin(@Param("id") Long id, @Param("now") LocalDateTime now);

    int updateUserPassword(@Param("id") Long id,
                           @Param("passwordHash") String passwordHash,
                           @Param("now") LocalDateTime now);

    int updateAdminPassword(@Param("id") Long id,
                            @Param("passwordHash") String passwordHash,
                            @Param("now") LocalDateTime now);

    int updateUserContact(@Param("id") Long id,
                          @Param("email") String email,
                          @Param("phone") String phone,
                          @Param("emailVerifiedAt") LocalDateTime emailVerifiedAt,
                          @Param("phoneVerifiedAt") LocalDateTime phoneVerifiedAt,
                          @Param("now") LocalDateTime now);

    int updateUserTotp(@Param("id") Long id,
                       @Param("secret") String secret,
                       @Param("now") LocalDateTime now);

    int insertLoginLog(LoginLogEntity log);

    VerificationCodeEntity selectLatestCode(@Param("target") String target,
                                            @Param("scene") String scene);

    int insertVerificationCode(VerificationCodeEntity code);

    int markCodeUsed(@Param("id") Long id, @Param("now") LocalDateTime now);

    int incrementCodeFailCount(@Param("id") Long id);
}
