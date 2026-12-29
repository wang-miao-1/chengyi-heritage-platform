package com.chengyi.dto;

import java.util.List;

public record QuizAttemptAnswerVO(
        Long questionId,
        String questionType,
        String stem,
        List<String> options,
        List<String> selectedOptions,
        List<String> correctOptions,
        String explanation,
        Integer seq,
        Boolean correct
) {
}
