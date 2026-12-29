package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * LearningProgressVO —— 学习进度返回
 */
public record LearningProgressVO(
        Long courseId,
        Long chapterId,
        Integer lastPosition,
        boolean completed,
        LocalDateTime updatedAt
) {
}
