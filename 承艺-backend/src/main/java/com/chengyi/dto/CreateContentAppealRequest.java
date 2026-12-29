package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateContentAppealRequest(
        @NotBlank(message = "申诉对象类型不能为空") @Size(max = 16, message = "申诉对象类型过长") String targetType,
        @NotNull(message = "申诉对象 id 不能为空") @Positive(message = "申诉对象 id 必须为正数") Long targetId,
        @NotBlank(message = "申诉理由不能为空") @Size(max = 2000, message = "申诉理由最多 2000 个字符") String reason,
        @Size(max = 10, message = "申诉证据最多 10 条") List<@NotBlank(message = "证据链接不能为空")
        @Size(max = 1000, message = "每条证据链接最多 1000 个字符") String> evidenceUrls) {
}
