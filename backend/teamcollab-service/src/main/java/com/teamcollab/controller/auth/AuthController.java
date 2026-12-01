package com.teamcollab.controller.auth;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.AuthException;
import com.teamcollab.pojo.dto.CheckVerificationCodeRequest;
import com.teamcollab.pojo.dto.LoginRequest;
import com.teamcollab.pojo.dto.RefreshTokenRequest;
import com.teamcollab.pojo.dto.RegisterRequest;
import com.teamcollab.pojo.dto.SendVerificationCodeRequest;
import com.teamcollab.pojo.vo.LoginResultVO;
import com.teamcollab.pojo.vo.UserBriefVO;
import com.teamcollab.pojo.vo.VerificationCodeVO;
import com.teamcollab.service.auth.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 认证入口：验证码、注册、登录、刷新与登出
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/verification-codes")
    @ResponseStatus(HttpStatus.CREATED)
    public VerificationCodeVO sendVerificationCode(@Valid @RequestBody SendVerificationCodeRequest body,
                                                   HttpServletRequest request) {
        return authService.sendVerificationCode(body, clientIp(request));
    }

    @PostMapping("/verification-code-checks")
    public ResponseEntity<Void> checkVerificationCode(@Valid @RequestBody CheckVerificationCodeRequest body) {
        authService.checkVerificationCode(body);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserBriefVO register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        return authService.register(body, clientIp(request));
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResultVO login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        return authService.login(body, clientIp(request), request.getHeader("User-Agent"));
    }

    @PutMapping("/sessions/current")
    public LoginResultVO refresh(@Valid @RequestBody RefreshTokenRequest body) {
        return authService.refresh(body);
    }

    @DeleteMapping("/sessions/current")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() {
        authService.logout(currentUser());
    }

    private LoginUser currentUser() {
        LoginUser current = UserContext.get();
        if (current == null) {
            throw AuthException.unauthorized();
        }
        return current;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
