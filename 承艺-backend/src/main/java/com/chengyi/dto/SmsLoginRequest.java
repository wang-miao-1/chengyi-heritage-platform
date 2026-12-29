package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 短信验证码登录请求。 */
public record SmsLoginRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "请输入短信验证码")
        @Pattern(regexp = "^\\d{6}$", message = "验证码应为 6 位数字")
        String code
) {
}
