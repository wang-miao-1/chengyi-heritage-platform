package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 切换关注请求
 */
public record FollowToggleRequest(
        @NotNull(message = "请指定被关注用户 id")
        Long followingId
) {
}
