package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MasterWorkReviewRequest(
        @NotNull(message = "请填写工艺规范评分")
        @Min(value = 0, message = "工艺规范评分须为 0-100")
        @Max(value = 100, message = "工艺规范评分须为 0-100")
        Integer craftsmanshipScore,

        @NotNull(message = "请填写文化表达评分")
        @Min(value = 0, message = "文化表达评分须为 0-100")
        @Max(value = 100, message = "文化表达评分须为 0-100")
        Integer culturalExpressionScore,

        @NotNull(message = "请填写创意表现评分")
        @Min(value = 0, message = "创意表现评分须为 0-100")
        @Max(value = 100, message = "创意表现评分须为 0-100")
        Integer creativityScore,

        @NotNull(message = "请填写完成度评分")
        @Min(value = 0, message = "完成度评分须为 0-100")
        @Max(value = 100, message = "完成度评分须为 0-100")
        Integer completenessScore,

        @NotBlank(message = "请填写复核意见")
        @Size(max = 2000, message = "复核意见最多 2000 字符")
        String comment
) {
}
