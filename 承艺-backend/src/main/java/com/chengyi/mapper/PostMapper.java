package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.dto.TopicVO;
import com.chengyi.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    @Select("SELECT topic AS topic, COUNT(*) AS postCount FROM post "
            + "WHERE deleted = 0 AND status = 'PUBLISHED' AND topic IS NOT NULL AND topic <> '' "
            + "GROUP BY topic ORDER BY postCount DESC, topic ASC")
    List<TopicVO> publishedTopics();
}
