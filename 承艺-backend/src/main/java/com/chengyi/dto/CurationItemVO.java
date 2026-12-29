package com.chengyi.dto;

public record CurationItemVO(
        Long id,
        String title,
        String imageUrl,
        Long ownerId,
        String ownerNickname,
        String note,
        Integer sortOrder,
        String workStatus
) {
}
