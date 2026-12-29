package com.chengyi.dto;

import java.util.List;

public record PublicCourseQuizVO(
        Long id,
        Long courseId,
        String title,
        Integer passScore,
        List<PublicQuizQuestionVO> questions
) {
}
