package com.chengyi.dto;

import java.util.List;

public record LearningPathDetailVO(Long id, String title, String description,
                                   List<LearningPathNodeVO> nodes) {
}
