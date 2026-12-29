package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.Work;
import org.apache.ibatis.annotations.Mapper;

/**
 * WorkMapper —— 作品数据访问
 */
@Mapper
public interface WorkMapper extends BaseMapper<Work> {
}
