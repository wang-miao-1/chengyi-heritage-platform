package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiGenerateRequest(
        @NotBlank(message = "请输入纹样描述") @Size(max = 2000, message = "纹样描述不能超过 2000 字") String prompt,
        Long referenceFileId,
        Long archiveId
) {
}
