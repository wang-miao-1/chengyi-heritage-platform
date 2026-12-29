package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

/**
 * ReviewApplicationRequest —— 传承人申请审核请求
 */
public record ReviewApplicationRequest(
        @NotNull(message = "请选择审核结果")
        Boolean approved,

        String remark
) {
}
