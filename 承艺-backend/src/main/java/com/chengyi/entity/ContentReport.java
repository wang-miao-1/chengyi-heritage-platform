package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("content_report")
public class ContentReport {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reporterId;

    private String targetType;

    private Long targetId;

    private String reason;

    private String description;

    private String status;

    private String handleRemark;

    private Long handledBy;

    private LocalDateTime handledAt;

    /** 仅 PENDING 时等于 reporterId，用于数据库唯一约束；处理后置空。 */
    private Long pendingReporterId;

    private LocalDateTime createdAt;
}
