package com.chengyi.dto;

/**
 * 非遗地图地区统计
 */
public record RegionStatVO(
        String region,
        long archiveCount
) {
}
