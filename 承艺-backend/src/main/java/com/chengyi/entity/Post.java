package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Post —— 社区帖子，对应 post 表
 */
@Data
@TableName("post")
public class Post {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String content;

    private String imageUrls;

    private String topic;

    /** PENDING / PUBLISHED / REJECTED / HIDDEN */
    private String status;

    private String reviewRemark;

    private Long reviewedBy;

    private java.time.LocalDateTime reviewedAt;

    private Integer likeCount;

    private Integer commentCount;

    private Long viewCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
