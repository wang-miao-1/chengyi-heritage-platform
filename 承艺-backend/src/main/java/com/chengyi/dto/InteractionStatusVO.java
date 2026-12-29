package com.chengyi.dto;

/** 单个目标的当前用户互动状态。 */
public record InteractionStatusVO(boolean liked, boolean favorited) {
}
