package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ProgressRequest(
        @NotNull(message = "请选择章节") Long chapterId,
        @Min(value = 0, message = "播放位置不能小于 0")
        @Max(value = 86400, message = "播放位置超出范围") Integer position
) {
}
