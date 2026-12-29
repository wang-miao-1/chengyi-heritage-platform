package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.Archive;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * ArchiveMapper —— 非遗档案数据访问
 */
@Mapper
public interface ArchiveMapper extends BaseMapper<Archive> {

    @Select("""
            SELECT COUNT(*) FROM archive a
            WHERE a.deleted = 0 AND a.status = 'PUBLISHED'
              AND (a.cover_url = #{url} OR a.cover_video_url = #{url}
                   OR a.gallery_urls LIKE #{jsonReference}
                   OR a.video_clips LIKE #{jsonReference}
                   OR a.rich_content LIKE #{htmlDoubleReference}
                   OR a.rich_content LIKE #{htmlSingleReference}
                   OR EXISTS (SELECT 1 FROM archive_step s
                              WHERE s.archive_id = a.id
                                AND (s.media_file_id = #{fileId} OR s.media_url = #{url})))
            """)
    long countPublishedFileReferences(@Param("fileId") Long fileId,
                                      @Param("url") String url,
                                      @Param("jsonReference") String jsonReference,
                                      @Param("htmlDoubleReference") String htmlDoubleReference,
                                      @Param("htmlSingleReference") String htmlSingleReference);
}
