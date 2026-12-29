package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 短信验证码注册请求，验证码由服务端校验并一次性消费。 */
public record SmsRegisterRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "请输入短信验证码")
        @Pattern(regexp = "^\\d{6}$", message = "验证码应为 6 位数字")
        String code,

        @Size(max = 20, message = "昵称最多 20 个字符")
        String nickname
) {
}
