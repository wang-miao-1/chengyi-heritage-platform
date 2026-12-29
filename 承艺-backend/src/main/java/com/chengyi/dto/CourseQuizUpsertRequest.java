package com.chengyi.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CourseQuizUpsertRequest(
        @NotBlank(message = "请填写测验标题") @Size(max = 100) String title,
        @NotNull(message = "请填写及格分数") @Min(0) @Max(100) Integer passScore,
        @NotBlank(message = "请选择测验状态") @Pattern(regexp = "DRAFT|PUBLISHED", message = "测验状态无效") String status,
        @NotNull(message = "请配置测验题目") @Size(min = 1, max = 50, message = "测验题目数量应为1至50题")
        List<@Valid QuizQuestionRequest> questions
) {
}
