package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("master_work_review")
public class MasterWorkReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long workId;
    private Long masterUserId;
    private Integer craftsmanshipScore;
    private Integer culturalExpressionScore;
    private Integer creativityScore;
    private Integer completenessScore;
    private Integer totalScore;
    private String reviewComment;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
