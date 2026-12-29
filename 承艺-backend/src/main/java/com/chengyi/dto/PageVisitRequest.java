package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PageVisitRequest(
        @NotBlank(message = "页面路径不能为空")
        @Size(max = 255, message = "页面路径过长")
        String path
) {
}
