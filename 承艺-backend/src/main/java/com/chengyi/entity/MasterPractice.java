package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("master_practice")
public class MasterPractice {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long workId;
    private Long studentUserId;
    private Long courseId;
    private Long assignedMasterId;
    private Integer score;
    private String reviewComment;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
