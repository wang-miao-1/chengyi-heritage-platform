package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * InteractionTargetRequest —— 点赞/收藏切换请求
 */
public record InteractionTargetRequest(
        @NotBlank(message = "请指定对象类型")
        String targetType,

        @NotNull(message = "请指定对象 id")
        Long targetId
) {
}
