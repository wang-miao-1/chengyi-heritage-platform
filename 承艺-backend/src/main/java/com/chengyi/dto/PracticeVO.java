package com.chengyi.dto;

import java.time.LocalDateTime;

public record PracticeVO(
        Long id,
        Long workId,
        String workTitle,
        String workImageUrl,
        String workStatus,
        Long studentUserId,
        String studentName,
        Long courseId,
        String courseTitle,
        Long assignedMasterId,
        String assignedMasterName,
        Integer score,
        String comment,
        Long reviewedBy,
        String reviewerName,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt
) {
}
