package com.chengyi.dto;

/** 收藏切换后的状态与目标最新收藏数。 */
public record FavoriteInteractionVO(boolean favorited, long count) {
}
