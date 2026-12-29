package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.SiteVisit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SiteVisitMapper extends BaseMapper<SiteVisit> {

    @Select("SELECT COUNT(*) FROM site_visit")
    long totalVisits();

    @Select("SELECT COUNT(DISTINCT visitor_hash) FROM site_visit")
    long totalVisitors();

    @Select("SELECT COUNT(*) FROM site_visit WHERE created_at >= CURRENT_DATE")
    long todayVisits();

    @Select("SELECT COUNT(DISTINCT visitor_hash) FROM site_visit WHERE created_at >= CURRENT_DATE")
    long todayVisitors();
}
