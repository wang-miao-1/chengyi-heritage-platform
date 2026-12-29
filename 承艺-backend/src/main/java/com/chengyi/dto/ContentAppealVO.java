package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ContentAppealVO(
        Long id,
        String targetType,
        Long targetId,
        String targetTitle,
        String currentTargetStatus,
        Long appellantId,
        String appellantNickname,
        String appellantAvatarUrl,
        String reason,
        List<String> evidenceUrls,
        String status,
        String handleRemark,
        Long handledBy,
        String handlerNickname,
        LocalDateTime handledAt,
        LocalDateTime createdAt) {
}
