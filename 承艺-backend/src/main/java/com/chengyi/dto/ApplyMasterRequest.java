package com.chengyi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * ApplyMasterRequest —— 传承人申请请求
 */
public record ApplyMasterRequest(
        @NotBlank(message = "请填写真实姓名")
        @Size(max = 50, message = "真实姓名最多 50 字符")
        String realName,

        @NotBlank(message = "请填写工艺类型")
        @Size(max = 100, message = "工艺类型最多 100 字符")
        String craftType,

        @Size(max = 1000, message = "个人简介最多 1000 字符")
        String bio,

        @Size(max = 9, message = "最多选择 9 个已有作品")
        List<@NotNull Long> workIds,

        @Size(max = 9, message = "最多上传 9 张代表作图片")
        List<@NotNull Long> imageFileIds
) {
}
