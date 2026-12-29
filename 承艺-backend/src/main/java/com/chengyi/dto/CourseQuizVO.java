package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CourseQuizVO(
        Long id,
        Long courseId,
        String title,
        Integer passScore,
        String status,
        List<QuizQuestionVO> questions,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
