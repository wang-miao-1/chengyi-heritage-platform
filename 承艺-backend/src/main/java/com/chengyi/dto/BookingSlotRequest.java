package com.chengyi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record BookingSlotRequest(
        @NotNull(message = "请选择日期") LocalDate slotDate,
        @NotNull(message = "请选择开始时间") LocalTime startTime,
        @NotNull(message = "请选择结束时间") LocalTime endTime,
        @NotNull(message = "请填写容量")
        @Min(value = 1, message = "容量至少为 1")
        @Max(value = 100, message = "容量不能超过 100") Integer capacity
) {
}
