package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TagRequest(
        @NotBlank(message = "请填写标签名称")
        @Size(max = 30, message = "标签名称最多 30 字符")
        String name,
        Integer sort,
        Boolean enabled
) {
}
