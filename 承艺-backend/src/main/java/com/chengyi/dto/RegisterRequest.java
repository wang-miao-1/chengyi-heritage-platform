package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * RegisterRequest —— 注册请求体
 */
public record RegisterRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "请输入短信验证码")
        @Pattern(regexp = "^\\d{6}$", message = "验证码应为 6 位数字")
        String code,

        @NotBlank(message = "请输入密码")
        @Size(min = 6, max = 32, message = "密码长度需为 6-32 位")
        String password,

        @Size(max = 20, message = "昵称最多 20 个字符")
        String nickname
) {
}
