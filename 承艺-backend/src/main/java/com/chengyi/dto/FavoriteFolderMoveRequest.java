package com.chengyi.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record FavoriteFolderMoveRequest(
        @NotEmpty(message = "收藏 id 列表不能为空")
        @Size(max = 100, message = "单次最多移动 100 条收藏")
        List<@NotNull(message = "收藏 id 不能为空") @Positive(message = "收藏 id 必须为正数") Long> favoriteIds,

        @Positive(message = "收藏夹 id 必须为正数")
        Long folderId
) {
}
