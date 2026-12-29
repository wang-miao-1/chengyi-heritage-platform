package com.chengyi.dto;

import java.util.List;

public record LearningDashboardVO(int courseCount, int completedCourseCount,
                                  int completedChapterCount, List<CourseLearningVO> courses) {
}
