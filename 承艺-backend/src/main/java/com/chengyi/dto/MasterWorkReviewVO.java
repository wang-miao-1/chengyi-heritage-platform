package com.chengyi.dto;

import java.time.LocalDateTime;

public record MasterWorkReviewVO(
        Long id,
        Long workId,
        String workTitle,
        String workImageUrl,
        String workStatus,
        Long masterUserId,
        String masterNickname,
        String masterAvatarUrl,
        Integer craftsmanshipScore,
        Integer culturalExpressionScore,
        Integer creativityScore,
        Integer completenessScore,
        Integer totalScore,
        String comment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
