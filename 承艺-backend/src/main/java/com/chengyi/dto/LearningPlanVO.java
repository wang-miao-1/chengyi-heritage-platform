package com.chengyi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LearningPlanVO(
        Long id,
        Long courseId,
        String courseTitle,
        String courseCoverUrl,
        LocalDate weekStart,
        LocalDate weekEnd,
        Integer targetChapters,
        Integer targetMinutes,
        String status,
        Integer completedChapters,
        Long learningMinutes,
        Double chapterProgress,
        Double minuteProgress,
        Boolean completed,
        Boolean overdue,
        String reminderMessage,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
