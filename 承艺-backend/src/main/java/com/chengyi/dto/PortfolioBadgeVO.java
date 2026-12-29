package com.chengyi.dto;

public record PortfolioBadgeVO(
        String key,
        String title,
        String description,
        boolean earned,
        int progress,
        long current,
        long target
) {
}
