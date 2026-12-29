package com.chengyi.dto;

/**
 * 答题结果
 */
public record QuizResultVO(
        boolean correct,
        String correctOption,
        String explanation,
        int earnedPoints
) {
}
