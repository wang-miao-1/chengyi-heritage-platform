package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

/**
 * AuditRequest —— 作品审核请求
 */
public record AuditRequest(
        @NotNull(message = "请选择审核结果")
        Boolean approved,

        String remark
) {
}
