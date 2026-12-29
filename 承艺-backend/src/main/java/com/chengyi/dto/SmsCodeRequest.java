package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 短信验证码发送请求。 */
public record SmsCodeRequest(
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "请指定验证码用途")
        @Pattern(regexp = "LOGIN|REGISTER", message = "不支持的验证码用途")
        String purpose
) {
}
