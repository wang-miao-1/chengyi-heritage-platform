package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

public record CategoryStatusRequest(
        @NotNull(message = "请选择启用状态") Boolean enabled
) {
}
