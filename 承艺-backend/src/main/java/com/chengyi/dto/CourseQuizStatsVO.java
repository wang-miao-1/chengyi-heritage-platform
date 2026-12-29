package com.chengyi.dto;

import java.math.BigDecimal;
import java.util.List;

public record CourseQuizStatsVO(
        Long quizId,
        Long attemptCount,
        Long learnerCount,
        BigDecimal averageScore,
        BigDecimal passRate,
        List<QuizQuestionStatsVO> questions
) {
}
