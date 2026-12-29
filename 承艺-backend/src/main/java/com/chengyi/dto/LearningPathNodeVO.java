package com.chengyi.dto;

public record LearningPathNodeVO(Long id, Long courseId, String courseTitle, String title,
                                 String description, Long prerequisiteId, Integer seq,
                                 boolean completed, boolean unlocked) {
}
