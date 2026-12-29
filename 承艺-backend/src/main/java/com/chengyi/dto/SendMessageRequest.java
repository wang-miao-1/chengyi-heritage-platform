package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 发送私信请求
 */
public record SendMessageRequest(
        Long receiverId,
        @NotBlank(message = "消息内容不能为空")
        @Size(max = 2000, message = "消息内容不能超过 2000 字")
        String content
) {
}
