package com.chengyi.dto;

public record ArchiveVideoClipVO(
        String title,
        String url,
        Integer startSeconds,
        Integer endSeconds,
        Integer sort
) {
}
