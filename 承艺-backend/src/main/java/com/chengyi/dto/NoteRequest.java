package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NoteRequest(
        @NotNull(message = "课程不能为空") Long courseId,
        @NotNull(message = "章节不能为空") Long chapterId,
        @NotBlank(message = "笔记内容不能为空") @Size(max = 2000, message = "笔记最多 2000 字") String content,
        @Min(0) @Max(86400) Integer position
) {
}
