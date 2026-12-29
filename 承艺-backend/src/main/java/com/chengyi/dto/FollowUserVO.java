package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 关注用户卡片
 */
public record FollowUserVO(
        Long userId,
        String nickname,
        String avatarUrl,
        String bio,
        String role,
        LocalDateTime followedAt
) {
}
