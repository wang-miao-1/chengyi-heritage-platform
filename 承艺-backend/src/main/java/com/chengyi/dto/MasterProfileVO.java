package com.chengyi.dto;

import java.util.List;

public record MasterProfileVO(
        Long userId,
        String realName,
        String nickname,
        String avatarUrl,
        String craftType,
        String bio,
        List<WorkVO> works,
        List<CourseVO> courses
) {
}
