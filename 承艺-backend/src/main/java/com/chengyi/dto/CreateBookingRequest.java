package com.chengyi.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateBookingRequest(
        @NotNull(message = "请选择预约时段") Long slotId,
        @Size(max = 500, message = "备注最多 500 字符") String remark
) {
}
