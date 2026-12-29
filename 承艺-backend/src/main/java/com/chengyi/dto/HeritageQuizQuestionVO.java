package com.chengyi.dto;

import java.util.List;

/**
 * 非遗答题题目（不含正确答案）
 */
public record HeritageQuizQuestionVO(
        Long id,
        String category,
        String question,
        List<QuizOption> options,
        String difficulty
) {
    public record QuizOption(String key, String text) {
    }
}
