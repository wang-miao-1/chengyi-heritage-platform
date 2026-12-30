package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * AdminUserVO —— 后台用户列表安全视图
 * 显式剔除密码哈希与令牌版本等敏感字段，避免通过管理接口序列化泄露。
 */
public record AdminUserVO(
        Long id,
        String phone,
        String nickname,
        String role,
        String status,
        String avatarUrl,
        Integer points,
        Integer level,
        LocalDateTime createdAt
) {
}
