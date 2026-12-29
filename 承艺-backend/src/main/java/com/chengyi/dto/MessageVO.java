package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 私信消息
 */
public record MessageVO(
        Long id,
        Long senderId,
        Long receiverId,
        String content,
        boolean read,
        LocalDateTime createdAt
) {
}
