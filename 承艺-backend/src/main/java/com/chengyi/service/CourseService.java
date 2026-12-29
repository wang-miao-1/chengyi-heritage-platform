package com.chengyi.service;

import com.chengyi.dto.ChapterRequest;
import com.chengyi.dto.CourseDetailVO;
import com.chengyi.dto.CourseVO;
import com.chengyi.dto.CreateCourseRequest;
import com.chengyi.dto.LearningDashboardVO;
import com.chengyi.dto.LearningProgressVO;
import com.chengyi.dto.PageResult;
import com.chengyi.security.CurrentUser;

public interface CourseService {

    PageResult<CourseVO> page(int page, int size, String craftType, String difficulty);

    /** 已发布课程按工艺与难度的实际数量，用于隐藏零结果筛选项。 */
    java.util.Map<String, java.util.Map<String, Long>> facets();

    PageResult<CourseVO> managePage(int page, int size, String craftType, String difficulty, CurrentUser user);

    CourseDetailVO detail(Long id, CurrentUser user);

    CourseVO create(CreateCourseRequest request, CurrentUser user);

    CourseVO update(Long courseId, CreateCourseRequest request, CurrentUser user);

    CourseVO publish(Long courseId, CurrentUser user);

    void delete(Long courseId, CurrentUser user);

    CourseVO publishChapter(Long courseId, ChapterRequest request, CurrentUser user);

    CourseVO updateChapter(Long courseId, Long chapterId, ChapterRequest request, CurrentUser user);

    void deleteChapter(Long courseId, Long chapterId, CurrentUser user);

    LearningProgressVO markProgress(Long userId, Long courseId, Long chapterId, Integer position);

    LearningProgressVO markComplete(Long userId, Long courseId, Long chapterId);

    LearningDashboardVO dashboard(Long userId);
}
