package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FavoriteFolderRequest(
        @NotBlank(message = "请填写收藏夹名称")
        @Size(max = 30, message = "收藏夹名称最多 30 字符")
        String name
) {
}
