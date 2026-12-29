package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateContentReportRequest(
        @NotBlank(message = "举报对象类型不能为空") @Size(max = 16, message = "举报对象类型过长") String targetType,
        @NotNull(message = "举报对象 id 不能为空") @Positive(message = "举报对象 id 必须为正数") Long targetId,
        @NotBlank(message = "举报原因不能为空") @Size(max = 50, message = "举报原因最多 50 个字符") String reason,
        @Size(max = 1000, message = "举报描述最多 1000 个字符") String description) {
}
