package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.Comment;
import org.apache.ibatis.annotations.Mapper;

/**
 * CommentMapper —— 评论/回复数据访问
 */
@Mapper
public interface CommentMapper extends BaseMapper<Comment> {
}
