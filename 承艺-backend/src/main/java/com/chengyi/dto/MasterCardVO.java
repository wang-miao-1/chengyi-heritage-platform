package com.chengyi.dto;

public record MasterCardVO(
        Long userId,
        String realName,
        String nickname,
        String avatarUrl,
        String craftType,
        String bio
) {
}
