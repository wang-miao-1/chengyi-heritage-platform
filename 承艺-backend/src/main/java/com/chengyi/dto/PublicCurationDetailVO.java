package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PublicCurationDetailVO(
        Long id,
        String title,
        String description,
        String coverUrl,
        String ownerNickname,
        long itemCount,
        LocalDateTime publishedAt,
        List<PublicCurationItemVO> items
) {
}
