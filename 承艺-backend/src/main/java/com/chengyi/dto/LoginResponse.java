package com.chengyi.dto;

/**
 * LoginResponse —— 登录/注册成功后的返回
 */
public record LoginResponse(String token, String refreshToken, UserVO user) {
}
