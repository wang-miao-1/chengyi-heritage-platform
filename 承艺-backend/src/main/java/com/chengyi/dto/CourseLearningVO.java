package com.chengyi.dto;

import java.time.LocalDateTime;

public record CourseLearningVO(CourseVO course, Long currentChapterId, int completedChapters,
                               int totalChapters, Integer lastPosition, LocalDateTime lastLearnedAt) {
}
