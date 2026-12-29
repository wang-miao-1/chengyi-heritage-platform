package com.chengyi.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 打赏请求
 */
public record RewardRequest(
        @NotNull(message = "请指定作品")
        Long workId,

        @NotNull(message = "请指定打赏数量")
        @Min(value = 1, message = "打赏数量至少为 1")
        Integer amount,

        @Size(max = 200, message = "留言不能超过 200 字")
        String message
) {
}
