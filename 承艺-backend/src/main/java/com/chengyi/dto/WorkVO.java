package com.chengyi.dto;

import java.time.LocalDateTime;

/** 作品返回，作者仅包含公开资料。 */
public record WorkVO(
        Long id,
        Long ownerId,
        Long archiveId,
        String archiveName,
        String archiveHistory,
        String title,
        String imageUrl,
        Integer aiScore,
        String aiAdvice,
        String status,
        String auditRemark,
        Integer likeCount,
        Integer viewCount,
        LocalDateTime createdAt,
        String tag,
        String description,
        String craftStory,
        String coverUrl,
        LocalDateTime reviewedAt,
        LocalDateTime updatedAt,
        PublicAuthorVO author,
        Long courseId,
        String courseTitle,
        Long chapterId,
        String chapterTitle
) {
    /** 兼容旧模块的 13 参数构造器。 */
    public WorkVO(Long id, Long ownerId, Long archiveId, String archiveName, String title,
                  String imageUrl, Integer aiScore, String aiAdvice, String status,
                  String auditRemark, Integer likeCount, Integer viewCount,
                  LocalDateTime createdAt) {
        this(id, ownerId, archiveId, archiveName, null, title, imageUrl, aiScore, aiAdvice,
                status, auditRemark, likeCount, viewCount, createdAt, null, null, null,
                null, null, null, null, null, null, null, null);
    }
}
