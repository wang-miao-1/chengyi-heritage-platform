package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * CreateWorkRequest —— 创建与编辑作品请求。
 */
public record CreateWorkRequest(
        @NotBlank(message = "请填写作品标题")
        @Size(max = 100, message = "标题最多 100 个字符")
        String title,

        @NotNull(message = "请先上传作品图片")
        Long fileId,

        Long archiveId,

        Long courseId,

        Long chapterId,

        @Pattern(regexp = "MASTER_ORIGINAL|AI_INNOVATION|LEARNER_PRACTICE",
                message = "作品标签不合法")
        String tag,

        @Size(max = 5000, message = "作品说明最多 5000 字符")
        String description,

        @Size(max = 10000, message = "工艺故事最多 10000 字符")
        String craftStory
) {
}
