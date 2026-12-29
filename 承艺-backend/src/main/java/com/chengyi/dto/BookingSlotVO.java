package com.chengyi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record BookingSlotVO(
        Long id,
        Long masterUserId,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        Integer capacity,
        Integer booked,
        Integer remaining,
        LocalDateTime createdAt
) {
}
