package com.chengyi.security;

/**
 * CurrentUser —— 当前登录用户的轻量身份
 * 只放鉴权需要的字段，避免在请求上下文里塞完整实体
 */
public record CurrentUser(Long id, String role) {
}
