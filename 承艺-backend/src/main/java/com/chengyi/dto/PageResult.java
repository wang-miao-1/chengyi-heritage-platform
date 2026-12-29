package com.chengyi.dto;

import java.util.List;

/**
 * PageResult —— 通用分页返回
 */
public record PageResult<T>(List<T> records, long total, long page, long size) {
}
