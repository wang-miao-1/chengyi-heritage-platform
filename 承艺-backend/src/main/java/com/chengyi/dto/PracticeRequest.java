package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PracticeRequest(
        @NotNull(message = "课程不能为空") Long courseId,
        @NotNull(message = "章节不能为空") Long chapterId,
        @NotBlank(message = "请先上传练习图片") @Size(max = 512) String imageUrl,
        @Size(max = 500, message = "练习说明最多 500 字") String remark,
        Long workId
) {
}
