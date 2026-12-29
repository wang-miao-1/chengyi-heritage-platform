package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CuratedCollectionVO(
        Long id,
        Long ownerId,
        String title,
        String description,
        String coverUrl,
        String ownerNickname,
        String status,
        long itemCount,
        LocalDateTime publishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<CurationItemVO> items
) {
}
