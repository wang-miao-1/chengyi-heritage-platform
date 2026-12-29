package com.chengyi.dto;

/**
 * AdminStats —— 后台看板统计
 */
public record AdminStats(
        long userCount,
        long workCount,
        long approvedCount,
        long pendingCount,
        long aiTaskCount,
        long aiSuccessCount
) {
}
