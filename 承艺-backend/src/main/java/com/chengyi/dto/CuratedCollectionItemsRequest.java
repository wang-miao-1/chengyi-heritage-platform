package com.chengyi.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CuratedCollectionItemsRequest(
        @NotNull(message = "作品列表不能为空")
        @Size(max = 50, message = "每个策展最多收录 50 件作品")
        List<@Valid CuratedCollectionItemRequest> items
) {
}
