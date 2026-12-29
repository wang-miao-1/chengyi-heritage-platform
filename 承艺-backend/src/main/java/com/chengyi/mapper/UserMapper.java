package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * UserMapper —— 用户表数据访问
 * 继承 BaseMapper 即拥有单表增删改查能力
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Select("SELECT * FROM app_user WHERE id = #{userId} FOR UPDATE")
    User lockById(@Param("userId") Long userId);
}
