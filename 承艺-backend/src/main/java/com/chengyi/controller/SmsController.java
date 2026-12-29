package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.SmsCodeRequest;
import com.chengyi.security.PublicApi;
import com.chengyi.service.SmsVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "短信验证码")
@RestController
@RequestMapping("/auth/sms")
public class SmsController {

    private final SmsVerificationService smsService;

    public SmsController(SmsVerificationService smsService) {
        this.smsService = smsService;
    }

    @PublicApi
    @Operation(summary = "发送登录或注册验证码")
    @PostMapping("/send")
    public Result<Void> send(@Valid @RequestBody SmsCodeRequest request) {
        smsService.send(request.phone(), request.purpose());
        return Result.ok();
    }
}
