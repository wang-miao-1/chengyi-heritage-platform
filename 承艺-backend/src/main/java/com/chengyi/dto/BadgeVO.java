package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 用户勋章
 */
public record BadgeVO(
        String code,
        String name,
        String description,
        String icon,
        LocalDateTime earnedAt
) {
}
