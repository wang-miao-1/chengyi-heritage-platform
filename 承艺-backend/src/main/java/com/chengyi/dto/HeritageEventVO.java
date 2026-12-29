package com.chengyi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 非遗文化日历事件
 */
public record HeritageEventVO(
        Long id,
        String title,
        LocalDate eventDate,
        String description,
        String category,
        String coverUrl,
        String location,
        LocalDateTime createdAt
) {
}
