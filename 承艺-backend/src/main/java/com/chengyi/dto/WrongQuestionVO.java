package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record WrongQuestionVO(
        Long id,
        Long courseId,
        Long quizId,
        Long questionId,
        String questionType,
        String stem,
        List<String> options,
        List<String> correctOptions,
        String explanation,
        String status,
        Integer wrongCount,
        Integer retryCount,
        LocalDateTime lastWrongAt,
        LocalDateTime masteredAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
