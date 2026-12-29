package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuizQuestionRequest(
        Long id,
        @NotBlank(message = "请选择题目类型")
        @Pattern(regexp = "SINGLE|MULTIPLE|TRUE_FALSE", message = "题目类型无效") String questionType,
        @NotBlank(message = "请填写题干") @Size(max = 1000) String stem,
        @NotNull(message = "请配置题目选项") @Size(min = 2, max = 8, message = "每题应配置2至8个选项")
        List<@NotBlank @Size(max = 200) String> options,
        @NotNull(message = "请配置正确答案") @Size(min = 1, max = 8, message = "正确答案数量无效")
        List<@NotBlank @Size(max = 200) String> correctOptions,
        @Size(max = 2000) String explanation
) {
}
