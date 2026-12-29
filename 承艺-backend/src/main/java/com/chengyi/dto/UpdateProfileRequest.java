package com.chengyi.dto;

import jakarta.validation.constraints.Size;

/**
 * UpdateProfileRequest —— 修改个人资料
 * 字段为 null 表示不修改；昵称传空串会被拒绝
 */
public record UpdateProfileRequest(
        @Size(max = 30, message = "昵称最多 30 个字符")
        String nickname,

        @Size(max = 512, message = "头像地址过长")
        String avatarUrl
) {
}
