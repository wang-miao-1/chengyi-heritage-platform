package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 创建问题请求
 */
public record CreateQuestionRequest(
        @NotBlank(message = "问题标题不能为空")
        @Size(max = 200, message = "标题不能超过 200 字")
        String title,

        @NotBlank(message = "问题内容不能为空")
        String content,

        String category
) {
}
