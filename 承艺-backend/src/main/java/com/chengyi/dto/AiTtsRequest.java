package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiTtsRequest(
        @NotBlank(message = "讲解文案不能为空") @Size(max = 5000, message = "讲解文案不能超过 5000 字") String text,
        @Size(max = 40, message = "音色名过长") String voice
) {
}
