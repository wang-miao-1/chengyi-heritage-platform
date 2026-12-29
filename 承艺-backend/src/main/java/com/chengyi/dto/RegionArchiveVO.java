package com.chengyi.dto;

/**
 * 非遗地图中的档案条目
 */
public record RegionArchiveVO(
        Long id,
        String name,
        String craftType,
        String heritageLevel,
        String coverUrl,
        String intro
) {
}
