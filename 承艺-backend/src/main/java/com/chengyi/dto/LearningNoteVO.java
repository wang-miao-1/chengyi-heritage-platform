package com.chengyi.dto;

import java.time.LocalDateTime;

public record LearningNoteVO(Long id, Long courseId, Long chapterId, String content,
                             Integer position, LocalDateTime createdAt, LocalDateTime updatedAt) {
}
