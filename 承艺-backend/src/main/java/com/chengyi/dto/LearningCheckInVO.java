package com.chengyi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LearningCheckInVO(Long id, Long courseId, Long chapterId, LocalDate checkInDate,
                                Integer durationMinutes, String reflection,
                                LocalDateTime createdAt, LocalDateTime updatedAt) {
}
