package com.chengyi.dto;

import java.time.LocalDateTime;

public record AdminAiTaskVO(
        Long id,
        Long userId,
        Long workId,
        String taskType,
        String provider,
        String model,
        String status,
        String errorMsg,
        Integer durationMs,
        Integer tokens,
        Integer retryCount,
        String quotaState,
        LocalDateTime createdAt,
        LocalDateTime finishedAt
) {
}
