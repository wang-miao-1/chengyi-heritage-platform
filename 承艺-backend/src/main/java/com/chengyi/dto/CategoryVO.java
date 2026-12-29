package com.chengyi.dto;

import java.util.List;

/**
 * CategoryVO —— 分类返回，树接口使用 children，平铺接口 children 为空。
 */
public record CategoryVO(
        Long id,
        Long parentId,
        String name,
        Integer level,
        Integer sort,
        Boolean enabled,
        List<CategoryVO> children
) {
    public CategoryVO(Long id, Long parentId, String name, Integer level, Integer sort) {
        this(id, parentId, name, level, sort, true, List.of());
    }
}
