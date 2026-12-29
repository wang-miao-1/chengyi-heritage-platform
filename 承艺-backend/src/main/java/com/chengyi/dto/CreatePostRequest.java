package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * CreatePostRequest —— 发帖与编辑请求。
 */
public record CreatePostRequest(
        @NotBlank(message = "内容不能为空")
        @Size(max = 2000, message = "内容最多 2000 字符")
        String content,

        @Size(max = 9, message = "最多上传 9 张图片")
        List<@Size(max = 512, message = "图片地址过长") String> imageUrls,

        @NotBlank(message = "请选择话题")
        @Size(max = 50, message = "话题最多 50 字符")
        String topic
) {
}
