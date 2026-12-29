package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CuratedCollectionItemRequest(
        @NotNull(message = "请选择作品")
        @Positive(message = "作品编号不合法")
        Long workId,

        @Size(max = 500, message = "单品备注最多 500 个字符")
        String note
) {
}
