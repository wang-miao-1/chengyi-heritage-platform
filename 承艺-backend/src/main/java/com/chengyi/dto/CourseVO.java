package com.chengyi.dto;

import java.time.LocalDateTime;

/**
 * CourseVO —— 课程列表/概要返回
 */
public record CourseVO(
        Long id,
        String title,
        String intro,
        String coverUrl,
        String craftType,
        Long teacherId,
        String teacherName,
        String difficulty,
        String status,
        Integer viewCount,
        Integer likeCount,
        Integer chapterCount,
        LocalDateTime createdAt
) {
}
