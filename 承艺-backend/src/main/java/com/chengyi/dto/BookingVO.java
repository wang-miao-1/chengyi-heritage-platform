package com.chengyi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record BookingVO(
        Long id,
        Long userId,
        String userName,
        Long slotId,
        Long masterUserId,
        String masterName,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        String status,
        String remark,
        LocalDateTime createdAt,
        LocalDateTime confirmedAt,
        LocalDateTime cancelledAt,
        LocalDateTime completedAt
) {
}
