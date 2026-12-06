package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.LoginRequest;
import com.teamtask.pojo.dto.PasswordChangeRequest;
import com.teamtask.pojo.dto.RegisterRequest;
import com.teamtask.pojo.vo.LoginVO;
import com.teamtask.service.AuthService;
import com.teamtask.service.MemberService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final MemberService memberService;

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return Result.ok(authService.tenantLogin(request, httpRequest));
    }

    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        return Result.ok(authService.register(request, httpRequest));
    }

    @GetMapping("/me")
    public Result<LoginVO> me() {
        return Result.ok(authService.me());
    }

    @PostMapping("/password")
    public Result<Void> password(@Valid @RequestBody PasswordChangeRequest request) {
        memberService.changePassword(request);
        return Result.ok();
    }
}
