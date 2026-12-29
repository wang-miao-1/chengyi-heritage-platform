package com.chengyi.dto;

import java.time.LocalDateTime;

public record MasterReviewWorkVO(
        Long workId,
        String title,
        String imageUrl,
        String description,
        String craftStory,
        Long ownerId,
        String ownerNickname,
        LocalDateTime createdAt
) {
}
