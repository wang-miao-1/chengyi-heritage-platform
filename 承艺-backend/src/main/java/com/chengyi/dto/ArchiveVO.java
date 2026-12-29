package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 档案列表与详情返回；steps、richContent 等大字段可仅详情返回。 */
public record ArchiveVO(
        Long id,
        String name,
        String craftType,
        Long categoryId,
        String categoryName,
        String intro,
        String richContent,
        String history,
        String toolsMaterial,
        String region,
        String heritageLevel,
        String coverUrl,
        String coverVideoUrl,
        List<String> galleryUrls,
        List<ArchiveVideoClipVO> videoClips,
        List<String> tags,
        Long masterId,
        PublicAuthorVO master,
        String status,
        String reviewRemark,
        Long viewCount,
        Long createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<StepVO> steps
) {
    /** 兼容旧版档案摘要/详情构造器。 */
    public ArchiveVO(Long id, String name, String craftType, Long categoryId, String intro,
                     String history, String region, String heritageLevel, String coverUrl,
                     List<StepVO> steps) {
        this(id, name, craftType, categoryId, null, intro, null, history, null, region,
                heritageLevel, coverUrl, null, List.of(), List.of(), List.of(), null, null,
                null, null, 0L, null, null, null, steps);
    }

    public record StepVO(
            Integer seq,
            String title,
            String content,
            Integer startSeconds,
            Integer endSeconds,
            Long mediaFileId,
            String mediaUrl
    ) {
        public StepVO(Integer seq, String title, String content) {
            this(seq, title, content, null, null, null, null);
        }
    }
}
