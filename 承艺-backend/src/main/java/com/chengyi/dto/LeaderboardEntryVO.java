package com.chengyi.dto;

/**
 * 排行榜条目
 */
public record LeaderboardEntryVO(
        int rank,
        Long userId,
        String nickname,
        String avatarUrl,
        Integer level,
        long value
) {
}
