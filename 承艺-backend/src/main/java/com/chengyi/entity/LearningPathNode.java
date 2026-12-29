package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("learning_path_node")
public class LearningPathNode {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long pathId;
    private Long courseId;
    private String title;
    private String description;
    private Long prerequisiteId;
    private Integer seq;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
