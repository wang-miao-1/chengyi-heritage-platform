package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.FavoriteRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * FavoriteRecordMapper —— 收藏记录数据访问
 */
@Mapper
public interface FavoriteRecordMapper extends BaseMapper<FavoriteRecord> {
}
