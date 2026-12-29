package com.chengyi.dto;

import java.time.LocalDate;

/**
 * 签到记录
 */
public record CheckInRecordVO(
        LocalDate checkDate,
        int streakDays,
        int pointsAwarded
) {
}
