package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record GrowthReportVO(
        LocalDateTime generatedAt,
        LearningStats learning,
        WorkStats works,
        AiStats ai,
        MasterReviewStats masterReviews,
        List<MonthlyActivity> recentActivity,
        List<String> suggestions
) {
    public record LearningStats(int courseCount, int completedCourseCount, int startedChapterCount,
                                int completedChapterCount, int totalChapterCount,
                                double chapterCompletionRate, int noteCount, int practiceCount) {
    }

    public record WorkStats(int totalCount, int exhibitedCount, double exhibitionRate) {
    }

    public record AiStats(int reviewCount, Double averageScore, Integer bestScore) {
    }

    public record MasterReviewStats(int reviewCount, Double averageScore) {
    }

    public record MonthlyActivity(String month, int learningCount, int noteCount, int practiceCount,
                                  int workCount, int aiReviewCount, int masterReviewCount, int totalCount) {
    }
}
