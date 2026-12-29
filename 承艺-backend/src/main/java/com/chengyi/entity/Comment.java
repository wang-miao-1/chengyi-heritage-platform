package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Comment —— 评论/回复，对应 comment 表
 * targetType: POST / WORK / ARCHIVE
 */
@Data
@TableName("comment")
public class Comment {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** POST / WORK / ARCHIVE */
    private String targetType;

    private Long targetId;

    private Long userId;

    /** 父评论 id，顶级评论为 null */
    private Long parentId;

    /** 回复目标用户 id */
    private Long replyToUserId;

    private String content;

    private Integer likeCount;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;
}
