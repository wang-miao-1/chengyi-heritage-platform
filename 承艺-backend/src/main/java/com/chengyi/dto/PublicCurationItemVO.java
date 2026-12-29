package com.chengyi.dto;

public record PublicCurationItemVO(
        Long id,
        String title,
        String imageUrl,
        Long ownerId,
        String ownerNickname,
        String note
) {
}
