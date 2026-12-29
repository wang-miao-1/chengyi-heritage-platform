package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * CreateCommentRequest —— 评论/回复请求
 */
public record CreateCommentRequest(
        @NotBlank(message = "请指定评论对象类型")
        String targetType,

        @NotNull(message = "请指定评论对象 id")
        @Positive(message = "评论对象 id 必须为正数")
        Long targetId,

        Long parentId,

        Long replyToUserId,

        @NotBlank(message = "评论内容不能为空")
        @Size(max = 1000, message = "评论最多 1000 字符")
        String content
) {
}
