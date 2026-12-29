package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Work —— 学员作品，对应 work 表
 */
@Data
@TableName("work")
public class Work {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long archiveId;

    private Long courseId;

    private Long chapterId;

    private Long imageFileId;

    private String title;

    private String description;

    private String craftStory;

    private String imageUrl;

    /** 0-100，AI 点评总分 */
    private Integer aiScore;

    private String aiAdvice;

    private Long aiTaskId;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    /** ORIGINAL / AI / LEARNER */
    private String tag;

    private String coverUrl;

    private String auditRemark;

    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    private Integer likeCount;

    private Integer viewCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
