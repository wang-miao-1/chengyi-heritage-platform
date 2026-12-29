package com.chengyi.dto;

/** 已审核传承人的公开搜索信息，不暴露用户登录凭证。 */
public record MasterSearchVO(
        Long userId,
        String nickname,
        String avatarUrl,
        String realName,
        String craftType,
        String bio
) {
}
