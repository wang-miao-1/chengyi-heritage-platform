package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.MasterApplication;
import org.apache.ibatis.annotations.Mapper;

/**
 * MasterApplicationMapper —— 传承人申请数据访问
 */
@Mapper
public interface MasterApplicationMapper extends BaseMapper<MasterApplication> {
}
