package com.chengyi.dto;

import java.util.List;

/**
 * CourseDetailVO —— 课程详情返回，包含章节列表与当前用户的学习进度
 */
public record CourseDetailVO(
        CourseVO course,
        TeacherVO teacher,
        List<CourseChapterVO> chapters,
        LearningProgressVO progress,
        List<LearningProgressVO> chapterProgress
) {
}
