package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.LearningProgress;
import org.apache.ibatis.annotations.Mapper;

/**
 * LearningProgressMapper —— 学习进度数据访问
 */
@Mapper
public interface LearningProgressMapper extends BaseMapper<LearningProgress> {
}
