package com.chengyi.dto;

import java.time.LocalDateTime;

/** 收藏列表项，imageUrl 与 coverUrl 同值以兼容现有前端及封面字段命名。 */
public record FavoriteVO(
        Long id,
        String targetType,
        Long targetId,
        String title,
        String imageUrl,
        String coverUrl,
        LocalDateTime createdAt
) {
}
