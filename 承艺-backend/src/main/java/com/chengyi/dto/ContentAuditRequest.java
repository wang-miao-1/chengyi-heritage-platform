package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ContentAuditRequest(
        @NotNull(message = "请选择审核结果") Boolean approved,
        @Size(max = 500, message = "审核意见最多 500 字符") String remark
) {
}
