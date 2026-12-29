package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AiQuotaUpdateRequest(
        @NotNull(message = "请填写每日配额")
        @Min(value = 1, message = "每日配额不能小于 1")
        @Max(value = 100000, message = "每日配额不能超过 100000")
        Integer dailyQuota
) {
}
