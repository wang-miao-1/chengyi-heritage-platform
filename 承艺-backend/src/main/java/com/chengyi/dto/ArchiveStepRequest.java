package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ArchiveStepRequest(
        @NotNull(message = "请填写工序序号")
        @Min(value = 1, message = "工序序号从 1 开始")
        Integer seq,

        @NotBlank(message = "请填写工序标题")
        @Size(max = 100, message = "工序标题最多 100 字符")
        String title,

        @Size(max = 10000, message = "工序说明最多 10000 字符")
        String content,

        @Min(value = 0, message = "开始时间不能为负数")
        @Max(value = 86400, message = "开始时间超出范围")
        Integer startSeconds,

        @Min(value = 0, message = "结束时间不能为负数")
        @Max(value = 86400, message = "结束时间超出范围")
        Integer endSeconds,

        Long mediaFileId,

        @Size(max = 512, message = "媒体地址过长")
        String mediaUrl
) {
}
