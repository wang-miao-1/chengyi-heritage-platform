package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

public record SubmitPracticeRequest(
        @NotNull(message = "请选择练习作品") Long workId,
        Long courseId,
        Long masterUserId
) {
}
