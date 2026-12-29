package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record WrongQuestionRetryVO(
        Long wrongQuestionId,
        Long questionId,
        Boolean correct,
        String status,
        Integer wrongCount,
        Integer retryCount,
        List<String> correctOptions,
        String explanation,
        LocalDateTime masteredAt
) {
}
