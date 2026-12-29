package com.chengyi.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;

/**
 * AiTaskVO —— AI 任务状态与结果
 * result 为已解析的结构化 JSON，失败时为 null，前端只看 errorMsg
 */
public record AiTaskVO(
        Long id,
        Long workId,
        String taskType,
        Long archiveId,
        String inputUrl,
        String status,
        String provider,
        String model,
        JsonNode result,
        String errorMsg,
        Integer durationMs,
        Integer tokens,
        Integer retryCount,
        Boolean retryable,
        LocalDateTime createdAt,
        LocalDateTime finishedAt
) {
}
