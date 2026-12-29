package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        Long parentId,

        @NotBlank(message = "请填写分类名称")
        @Size(max = 50, message = "分类名称最多 50 字符")
        String name,

        Integer sort,

        Boolean enabled
) {
}
