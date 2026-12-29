package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 积分变动记录
 */
public record PointLogVO(
        Long id,
        int points,
        String reason,
        String sourceType,
        Long sourceId,
        LocalDateTime createdAt
) {
}
