package com.chengyi.dto;

/**
 * 每日非遗知识
 */
public record DailyKnowledgeVO(
        Long id,
        String title,
        String content,
        String category,
        java.time.LocalDate publishDate
) {
}
