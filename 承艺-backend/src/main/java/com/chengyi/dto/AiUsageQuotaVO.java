package com.chengyi.dto;

/** 用户侧 AI 配额：dailyQuota 每日上限，usedToday 今日已用（含预占），remainingToday 剩余可用。 */
public record AiUsageQuotaVO(int dailyQuota, int usedToday, int remainingToday) {
}
