package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PostVisibilityRequest(
        @NotBlank(message = "请选择公开状态")
        @Pattern(regexp = "PUBLISHED|HIDDEN", message = "公开状态只能为 PUBLISHED 或 HIDDEN")
        String status
) {
}
