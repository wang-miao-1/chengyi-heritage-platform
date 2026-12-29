package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * ArchiveStep —— 档案工序步骤，对应 archive_step 表
 */
@Data
@TableName("archive_step")
public class ArchiveStep {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long archiveId;

    /** 步骤序号，从 1 开始 */
    private Integer seq;

    private String title;

    private String content;

    private Integer startSeconds;

    private Integer endSeconds;

    private Long mediaFileId;

    private String mediaUrl;
}
