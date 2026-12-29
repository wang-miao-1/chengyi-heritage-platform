package com.chengyi.dto;

import java.util.List;

public record QuizQuestionVO(
        Long id,
        String questionType,
        String stem,
        List<String> options,
        List<String> correctOptions,
        String explanation,
        Integer seq
) {
}
