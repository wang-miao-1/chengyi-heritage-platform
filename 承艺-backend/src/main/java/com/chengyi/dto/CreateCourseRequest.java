package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * CreateCourseRequest —— 创建课程请求
 */
public record CreateCourseRequest(
        @NotBlank(message = "请填写课程标题")
        @Size(max = 100, message = "标题最多 100 个字符")
        String title,

        String intro,

        String coverUrl,

        @NotBlank(message = "请填写工艺类别")
        String craftType,

        @NotBlank(message = "请选择课程难度")
        String difficulty
) {
}
