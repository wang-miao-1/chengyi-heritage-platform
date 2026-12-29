package com.chengyi.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuizAttemptRequest(
        @NotNull(message = "作答列表不能为空") @Size(max = 50, message = "作答数量不能超过50题")
        List<@Valid QuizAnswerRequest> answers
) {
}
