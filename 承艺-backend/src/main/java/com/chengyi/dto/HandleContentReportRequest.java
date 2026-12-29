package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record HandleContentReportRequest(
        @NotBlank(message = "处理结果不能为空")
        @Pattern(regexp = "(?i:RESOLVED|REJECTED)", message = "处理结果仅支持 RESOLVED 或 REJECTED")
        String status,
        @NotBlank(message = "处理意见不能为空") @Size(max = 1000, message = "处理意见最多 1000 个字符") String remark) {
}
