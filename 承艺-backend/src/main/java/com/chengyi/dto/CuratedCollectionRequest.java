package com.chengyi.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CuratedCollectionRequest(
        @NotBlank(message = "请填写策展标题")
        @Size(max = 100, message = "策展标题最多 100 个字符")
        String title,

        @Size(max = 2000, message = "策展描述最多 2000 个字符")
        String description,

        @Size(max = 500, message = "封面地址最多 500 个字符")
        String coverUrl,

        @Pattern(regexp = "DRAFT|PUBLISHED", message = "策展状态不合法")
        String status,

        @Valid
        @Size(max = 50, message = "每个策展最多收录 50 件作品")
        List<CuratedCollectionItemRequest> items
) {
}
