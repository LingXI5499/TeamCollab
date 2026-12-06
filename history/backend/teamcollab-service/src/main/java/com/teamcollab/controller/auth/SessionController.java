package com.teamcollab.controller.auth;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.AuthException;
import com.teamcollab.pojo.dto.BindContactRequest;
import com.teamcollab.pojo.dto.ChangePasswordRequest;
import com.teamcollab.pojo.dto.TotpBindRequest;
import com.teamcollab.pojo.vo.CurrentUserVO;
import com.teamcollab.pojo.vo.SessionVO;
import com.teamcollab.pojo.vo.TeamBriefVO;
import com.teamcollab.pojo.vo.TotpSecretVO;
import com.teamcollab.service.auth.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 我的会话与资料：设备管理、改密、当前用户、我的团队
@RestController
@RequestMapping("/api")
public class SessionController {

    private final AuthService authService;

    public SessionController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/sessions")
    public List<SessionVO> listSessions() {
        return authService.listSessions(currentUser());
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeSession(@PathVariable String sessionId) {
        authService.revokeSession(currentUser(), sessionId);
    }

    @GetMapping("/users/me")
    public CurrentUserVO currentUserInfo() {
        return authService.currentUser(currentUser());
    }

    @GetMapping("/users/me/teams")
    public List<TeamBriefVO> myTeams() {
        return authService.myTeams(currentUser());
    }

    @PutMapping("/users/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest body) {
        authService.changePassword(currentUser(), body);
    }

    @PutMapping("/users/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void bindContact(@Valid @RequestBody BindContactRequest body) {
        authService.bindContact(currentUser(), body);
    }

    @PostMapping("/users/me/totp-secret")
    @ResponseStatus(HttpStatus.CREATED)
    public TotpSecretVO createTotpSecret() {
        return authService.createTotpSecret(currentUser());
    }

    @PutMapping("/users/me/totp-secret")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void bindTotp(@Valid @RequestBody TotpBindRequest body) {
        authService.bindTotp(currentUser(), body);
    }

    private LoginUser currentUser() {
        LoginUser current = UserContext.get();
        if (current == null) {
            throw AuthException.unauthorized();
        }
        return current;
    }
}
