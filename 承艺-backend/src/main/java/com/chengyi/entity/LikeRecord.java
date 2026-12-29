package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * LikeRecord —— 点赞记录，对应 like_record 表
 */
@Data
@TableName("like_record")
public class LikeRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** POST / WORK / ARCHIVE / COMMENT */
    private String targetType;

    private Long targetId;

    private LocalDateTime createdAt;
}
