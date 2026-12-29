package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

public record TagStatusRequest(@NotNull(message = "请指定标签状态") Boolean enabled) {
}
