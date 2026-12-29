package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CheckInRequest(
        @NotNull(message = "课程不能为空") Long courseId,
        @NotNull(message = "章节不能为空") Long chapterId,
        @NotNull(message = "学习时长不能为空")
        @Min(value = 1, message = "学习时长至少为 1 分钟")
        @Max(value = 1440, message = "单日学习时长不能超过 1440 分钟") Integer durationMinutes,
        @Size(max = 1000, message = "学习心得最多 1000 字") String reflection
) {
}
