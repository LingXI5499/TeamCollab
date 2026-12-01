package com.teamcollab.service.auth;

import com.teamcollab.context.LoginUser;
import com.teamcollab.pojo.dto.BindContactRequest;
import com.teamcollab.pojo.dto.ChangePasswordRequest;
import com.teamcollab.pojo.dto.CheckVerificationCodeRequest;
import com.teamcollab.pojo.dto.LoginRequest;
import com.teamcollab.pojo.dto.RefreshTokenRequest;
import com.teamcollab.pojo.dto.RegisterRequest;
import com.teamcollab.pojo.dto.SendVerificationCodeRequest;
import com.teamcollab.pojo.dto.TotpBindRequest;
import com.teamcollab.pojo.vo.CurrentUserVO;
import com.teamcollab.pojo.vo.LoginResultVO;
import com.teamcollab.pojo.vo.SessionVO;
import com.teamcollab.pojo.vo.TeamBriefVO;
import com.teamcollab.pojo.vo.TotpSecretVO;
import com.teamcollab.pojo.vo.UserBriefVO;
import com.teamcollab.pojo.vo.VerificationCodeVO;

import java.util.List;

// 认证与账号服务：注册、登录、会话、我的资料
public interface AuthService {

    VerificationCodeVO sendVerificationCode(SendVerificationCodeRequest request, String ip);

    void checkVerificationCode(CheckVerificationCodeRequest request);

    UserBriefVO register(RegisterRequest request, String ip);

    LoginResultVO login(LoginRequest request, String ip, String userAgent);

    LoginResultVO refresh(RefreshTokenRequest request);

    void logout(LoginUser current);

    List<SessionVO> listSessions(LoginUser current);

    void revokeSession(LoginUser current, String sessionId);

    void changePassword(LoginUser current, ChangePasswordRequest request);

    void bindContact(LoginUser current, BindContactRequest request);

    TotpSecretVO createTotpSecret(LoginUser current);

    void bindTotp(LoginUser current, TotpBindRequest request);

    CurrentUserVO currentUser(LoginUser current);

    List<TeamBriefVO> myTeams(LoginUser current);
}
