package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PostVO(
        Long id,
        Long userId,
        String content,
        List<String> imageUrls,
        String topic,
        String status,
        String reviewRemark,
        Integer likeCount,
        Integer commentCount,
        Long viewCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        PublicAuthorVO author
) {
}
