package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record LearningPlanRequest(
        @NotNull(message = "课程不能为空") @Positive(message = "课程编号不合法") Long courseId,
        @NotNull(message = "周开始日期不能为空") LocalDate weekStart,
        @NotNull(message = "目标章节数不能为空")
        @Min(value = 1, message = "目标章节数至少为 1") Integer targetChapters,
        @NotNull(message = "目标学习时长不能为空")
        @Min(value = 1, message = "目标学习时长至少为 1 分钟")
        @Max(value = 10080, message = "每周目标学习时长不能超过 10080 分钟") Integer targetMinutes
) {
}
