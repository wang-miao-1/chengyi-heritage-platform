package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * 问题列表项
 */
public record QuestionVO(
        Long id,
        Long userId,
        String userNickname,
        String userAvatar,
        String title,
        String content,
        String category,
        String status,
        int viewCount,
        int answerCount,
        int likeCount,
        LocalDateTime createdAt
) {
}
