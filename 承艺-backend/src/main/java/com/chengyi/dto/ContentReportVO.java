package com.chengyi.dto;

import java.time.LocalDateTime;

public record ContentReportVO(Long id, Long reporterId, String targetType, Long targetId,
                              String reason, String description, String status,
                              String handleRemark, Long handledBy, LocalDateTime handledAt,
                              LocalDateTime createdAt) {
}
