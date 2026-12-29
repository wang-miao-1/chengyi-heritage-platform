package com.chengyi.dto;

import java.util.List;

/**
 * 用户积分与等级概览
 */
public record PointsOverviewVO(
        int points,
        int level,
        int levelProgress,
        int nextLevelPoints,
        int currentLevelPoints,
        List<BadgeVO> badges
) {
}
