package com.chengyi.dto;

/**
 * CourseChapterVO —— 课程章节概要返回
 */
public record CourseChapterVO(
        Long id,
        Long courseId,
        String title,
        String videoUrl,
        Integer duration,
        String content,
        Integer seq
) {
}
