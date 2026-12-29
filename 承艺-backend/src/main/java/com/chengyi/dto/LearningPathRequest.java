package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LearningPathRequest(
        @NotBlank(message = "请填写路径名称") @Size(max = 100) String title,
        @Size(max = 1000) String description
) {
}
