package com.chengyi.dto;

/**
 * 我的答题统计
 */
public record QuizStatsVO(
        long answered,
        long correct,
        int accuracy,
        long totalQuestions
) {
}
