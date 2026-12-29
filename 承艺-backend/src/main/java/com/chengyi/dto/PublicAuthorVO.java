package com.chengyi.dto;

/** 作者公开展示信息，不包含手机号、账号状态等隐私字段。 */
public record PublicAuthorVO(
        Long id,
        String nickname,
        String avatarUrl,
        String bio,
        String role
) {
}
