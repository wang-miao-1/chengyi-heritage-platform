package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 批量查询点赞、收藏状态请求，单次最多 100 个目标。 */
public record InteractionStatusRequest(
        @NotBlank(message = "请指定对象类型")
        String targetType,

        @NotEmpty(message = "对象 id 列表不能为空")
        @Size(max = 100, message = "单次最多查询 100 个对象")
        List<@NotNull(message = "对象 id 不能为空") @Positive(message = "对象 id 必须为正数") Long> targetIds
) {
}
