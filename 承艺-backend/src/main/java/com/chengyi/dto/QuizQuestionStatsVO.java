package com.chengyi.dto;

import java.math.BigDecimal;

public record QuizQuestionStatsVO(
        Long questionId,
        String stem,
        Integer seq,
        Long answerCount,
        Long correctCount,
        BigDecimal accuracyRate
) {
}
