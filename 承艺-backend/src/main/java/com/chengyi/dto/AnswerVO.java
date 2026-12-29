package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 回答
 */
public record AnswerVO(
        Long id,
        Long questionId,
        Long userId,
        String userNickname,
        String userAvatar,
        String content,
        boolean accepted,
        int likeCount,
        LocalDateTime createdAt
) {
}
