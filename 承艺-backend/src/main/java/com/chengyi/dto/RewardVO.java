package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 打赏记录
 */
public record RewardVO(
        Long id,
        Long senderId,
        String senderNickname,
        String senderAvatar,
        Long receiverId,
        Long workId,
        String workTitle,
        int amount,
        String message,
        LocalDateTime createdAt
) {
}
