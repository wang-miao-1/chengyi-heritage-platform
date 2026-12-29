package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArchiveVideoClipRequest(
        @NotBlank(message = "请填写切片标题")
        @Size(max = 100, message = "切片标题最多 100 字符")
        String title,

        @NotBlank(message = "请填写切片视频地址")
        @Size(max = 512, message = "视频地址过长")
        String url,

        @Min(value = 0, message = "开始时间不能为负数")
        @Max(value = 86400, message = "开始时间超出范围")
        Integer startSeconds,

        @Min(value = 0, message = "结束时间不能为负数")
        @Max(value = 86400, message = "结束时间超出范围")
        Integer endSeconds,

        @Min(value = 0, message = "排序值不能为负数")
        Integer sort
) {
}
