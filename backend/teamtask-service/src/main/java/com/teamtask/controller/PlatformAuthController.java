package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.PlatformLoginRequest;
import com.teamtask.pojo.vo.LoginVO;
import com.teamtask.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform/auth")
@RequiredArgsConstructor
public class PlatformAuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody PlatformLoginRequest request, HttpServletRequest httpRequest) {
        return Result.ok(authService.platformLogin(request, httpRequest));
    }
}
