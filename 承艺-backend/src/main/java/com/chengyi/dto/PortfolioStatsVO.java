package com.chengyi.dto;

public record PortfolioStatsVO(
        long approvedWorks,
        long totalLikes,
        int avgAiScore,
        int bestAiScore,
        long aiReviewedWorks,
        long completedChapters,
        long completedCourses,
        long distinctCourses
) {
}
