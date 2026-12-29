package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

public record AssignPracticeRequest(
        @NotNull(message = "请选择负责传承人") Long masterUserId
) {
}
