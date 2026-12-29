package com.chengyi.dto;

import java.time.LocalDateTime;

public record PublicCurationSummaryVO(
        Long id,
        String title,
        String description,
        String coverUrl,
        String ownerNickname,
        long itemCount,
        LocalDateTime publishedAt
) {
}
