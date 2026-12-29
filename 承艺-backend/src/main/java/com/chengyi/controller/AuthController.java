package com.chengyi.controller;

import com.chengyi.common.BizException;
import com.chengyi.common.Result;
import com.chengyi.dto.ChangePasswordRequest;
import com.chengyi.dto.LoginRequest;
import com.chengyi.dto.LoginResponse;
import com.chengyi.dto.RegisterRequest;
import com.chengyi.dto.RefreshTokenRequest;
import com.chengyi.dto.SmsLoginRequest;
import com.chengyi.dto.SmsRegisterRequest;
import com.chengyi.dto.UpdateProfileRequest;
import com.chengyi.dto.UserVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.AuthService;
import com.chengyi.service.LoginAttemptLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AuthController —— 认证接口
 * POST /auth/register 注册、POST /auth/login 登录、GET /auth/me 当前用户
 */
@Tag(name = "认证")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final LoginAttemptLimiter loginAttemptLimiter;

    public AuthController(AuthService authService, LoginAttemptLimiter loginAttemptLimiter) {
        this.authService = authService;
        this.loginAttemptLimiter = loginAttemptLimiter;
    }

    @PublicApi
    @Operation(summary = "注册并登录")
    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request));
    }

    @PublicApi
    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        loginAttemptLimiter.check(request.phone());
        try {
            LoginResponse response = authService.login(request);
            loginAttemptLimiter.reset(request.phone());
            return Result.ok(response);
        } catch (BizException ex) {
            if (ex.getCode() == 401) {
                loginAttemptLimiter.recordFailure(request.phone());
            }
            throw ex;
        }
    }

    @PublicApi
    @Operation(summary = "短信验证码登录")
    @PostMapping("/sms/login")
    public Result<LoginResponse> loginWithSms(@Valid @RequestBody SmsLoginRequest request) {
        return Result.ok(authService.loginWithSms(request));
    }

    @PublicApi
    @Operation(summary = "短信验证码注册并登录")
    @PostMapping("/sms/register")
    public Result<LoginResponse> registerWithSms(@Valid @RequestBody SmsRegisterRequest request) {
        return Result.ok(authService.registerWithSms(request));
    }

    @PublicApi
    @Operation(summary = "刷新访问令牌")
    @PostMapping("/refresh")
    public Result<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return Result.ok(authService.refresh(request.refreshToken()));
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.currentUser(UserContext.require().id()));
    }

    @Operation(summary = "修改个人资料")
    @PutMapping("/me")
    public Result<UserVO> updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return Result.ok(authService.updateProfile(UserContext.require().id(), request));
    }

    @Operation(summary = "修改密码")
    @PostMapping("/change-password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(UserContext.require().id(), request.oldPassword(), request.newPassword());
        return Result.ok();
    }

    @Operation(summary = "账号注销（停用）")
    @PostMapping("/deactivate")
    public Result<Void> deactivate() {
        authService.deactivate(UserContext.require().id());
        return Result.ok();
    }
}
