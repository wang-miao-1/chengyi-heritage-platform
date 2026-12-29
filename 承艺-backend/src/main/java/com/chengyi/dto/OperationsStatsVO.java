package com.chengyi.dto;

public record OperationsStatsVO(
        long userCount,
        long archiveCount,
        long publishedArchiveCount,
        long workCount,
        long approvedWorkCount,
        long pendingWorkCount,
        long postCount,
        long publishedPostCount,
        long courseCount,
        long aiTaskCount,
        long aiSuccessCount,
        long totalVisitCount,
        long totalVisitorCount,
        long todayVisitCount,
        long todayVisitorCount
) {
}
