package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.CraftCategory;
import org.apache.ibatis.annotations.Mapper;

/**
 * CraftCategoryMapper —— 技艺分类数据访问
 */
@Mapper
public interface CraftCategoryMapper extends BaseMapper<CraftCategory> {
}
