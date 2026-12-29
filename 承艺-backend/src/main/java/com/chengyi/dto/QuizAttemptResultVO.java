package com.chengyi.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record QuizAttemptResultVO(
        Long attemptId,
        Long quizId,
        BigDecimal score,
        Integer correctCount,
        Integer questionCount,
        Integer passScore,
        Boolean passed,
        LocalDateTime submittedAt,
        List<QuizAttemptAnswerVO> answers
) {
}
