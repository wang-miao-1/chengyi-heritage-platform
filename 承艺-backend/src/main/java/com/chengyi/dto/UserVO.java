package com.chengyi.dto;

/**
 * UserVO —— 返回给前端的用户信息
 * 不包含密码、状态等内部字段
 */
public record UserVO(
        Long id,
        String phone,
        String nickname,
        String role,
        String avatarUrl,
        String bio,
        Integer points,
        Integer level
) {
}
