package com.chengyi.dto;

/**
 * DemoAccountVO —— 登录页演示账号
 * label 按数据库里该账号的真实角色生成，避免前端写死标签与真实账号不一致
 */
public record DemoAccountVO(String label, String phone, String password) {
}
