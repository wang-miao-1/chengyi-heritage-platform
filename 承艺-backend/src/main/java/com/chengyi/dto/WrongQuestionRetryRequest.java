package com.chengyi.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

public record WrongQuestionRetryRequest(
        @Size(max = 8, message = "选中选项数量无效") List<@Size(max = 200) String> selectedOptions
) {
}
