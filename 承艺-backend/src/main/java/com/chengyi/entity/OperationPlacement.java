package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("operation_placement")
public class OperationPlacement {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String position;
    private String title;
    private String subtitle;
    private String imageUrl;
    private String targetType;
    private Long targetId;
    private String linkUrl;
    private Integer sort;
    private Integer enabled;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
