package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 答题提交请求
 */
public record QuizSubmitRequest(
        @NotNull(message = "题目 id 不能为空")
        Long questionId,

        @NotBlank(message = "请选择答案")
        @Pattern(regexp = "^[ABCD]$", message = "答案只能是 A/B/C/D")
        String selectedOption
) {
}
