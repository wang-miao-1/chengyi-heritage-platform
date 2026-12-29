package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * LoginRequest —— 登录请求体
 */
public record LoginRequest(
        @NotBlank(message = "请输入手机号")
        String phone,

        @NotBlank(message = "请输入密码")
        String password
) {
}
