package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.LikeRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * LikeRecordMapper —— 点赞记录数据访问
 */
@Mapper
public interface LikeRecordMapper extends BaseMapper<LikeRecord> {
}
