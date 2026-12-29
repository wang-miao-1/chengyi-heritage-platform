package com.chengyi.dto;

import java.time.LocalDateTime;

/** 我的点赞列表项，包含可直接用于用户中心卡片的公开展示信息。 */
public record LikeVO(
        Long id,
        String targetType,
        Long targetId,
        String title,
        String imageUrl,
        String coverUrl,
        LocalDateTime createdAt
) {
}
