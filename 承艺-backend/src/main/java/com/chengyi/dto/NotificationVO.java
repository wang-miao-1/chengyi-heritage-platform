package com.chengyi.dto;

import java.time.LocalDateTime;

public record NotificationVO(Long id, String type, String title, String content,
                             String targetType, Long targetId, LocalDateTime readAt,
                             LocalDateTime createdAt) {
}
