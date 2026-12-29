package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 提交回答请求
 */
public record CreateAnswerRequest(
        @NotBlank(message = "回答内容不能为空")
        String content
) {
}
