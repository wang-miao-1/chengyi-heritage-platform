package com.chengyi.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 签到状态与奖励预览
 */
public record CheckInStatusVO(
        boolean checkedToday,
        int streakDays,
        long totalDays,
        int todayPoints,
        int nextRewardPoints,
        List<LocalDate> recentDates
) {
}
