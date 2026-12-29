package com.chengyi.dto;

/**
 * 关注关系统计
 */
public record FollowStatsVO(
        long followerCount,
        long followingCount,
        boolean isFollowing
) {
}
