package com.chengyi.dto;

/** 点赞切换后的状态与目标最新点赞数。 */
public record LikeInteractionVO(boolean liked, long count) {
}
