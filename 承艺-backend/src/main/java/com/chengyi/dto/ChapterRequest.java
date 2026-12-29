package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * ChapterRequest —— 发布/更新章节请求
 */
public record ChapterRequest(
        @NotBlank(message = "请填写章节标题")
        String title,

        String videoUrl,

        Integer duration,

        String content,

        Integer seq
) {
}
