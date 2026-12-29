package com.chengyi.dto;

import java.util.List;

public record PublicQuizQuestionVO(
        Long id,
        String questionType,
        String stem,
        List<String> options,
        Integer seq
) {
}
