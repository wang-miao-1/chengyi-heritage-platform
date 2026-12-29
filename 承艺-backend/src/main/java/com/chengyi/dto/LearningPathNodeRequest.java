package com.chengyi.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LearningPathNodeRequest(
        @NotNull(message = "请选择课程") Long courseId,
        @NotBlank(message = "请填写节点名称") @Size(max = 100) String title,
        @Size(max = 500) String description,
        Long prerequisiteId,
        @Min(0) Integer seq
) {
}
