package com.chengyi.dto;

import java.time.LocalDateTime;

public record PracticeSubmissionVO(Long id, Long courseId, Long chapterId, Long workId, String imageUrl,
                                   String remark, LocalDateTime createdAt, String workStatus, Integer aiScore) {
}
