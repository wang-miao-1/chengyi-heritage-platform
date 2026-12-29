package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.dto.HotKeywordVO;
import com.chengyi.entity.SearchEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SearchEventMapper extends BaseMapper<SearchEvent> {

    @Select("""
            SELECT keyword AS keyword, COUNT(*) AS search_count
            FROM search_event
            GROUP BY keyword
            ORDER BY search_count DESC, keyword ASC
            LIMIT #{limit}
            """)
    List<HotKeywordVO> findHotKeywords(@Param("limit") int limit);
}
