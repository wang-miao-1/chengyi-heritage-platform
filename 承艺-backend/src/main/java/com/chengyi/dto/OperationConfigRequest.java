package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OperationConfigRequest(
        @NotBlank(message = "请填写配置键")
        @Pattern(regexp = "[A-Za-z][A-Za-z0-9_.-]{0,79}", message = "配置键格式不正确")
        String key,

        @Size(max = 10000, message = "配置值最多 10000 字符")
        String value,

        @Size(max = 255, message = "配置说明最多 255 字符")
        String description,

        Boolean isPublic
) {
}
