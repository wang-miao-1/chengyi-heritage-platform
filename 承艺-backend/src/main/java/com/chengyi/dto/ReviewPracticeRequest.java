package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewPracticeRequest(
        @NotNull(message = "请填写评分")
        @Min(value = 0, message = "评分不能低于 0")
        @Max(value = 100, message = "评分不能超过 100") Integer score,
        @NotBlank(message = "请填写人工点评")
        @Size(max = 2000, message = "点评最多 2000 字符") String comment
) {
}
