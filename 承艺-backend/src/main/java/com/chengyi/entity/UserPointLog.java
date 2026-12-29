package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * UserPointLog —— 积分变动记录，对应 user_point_log 表
 */
@Data
@TableName("user_point_log")
public class UserPointLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Integer points;

    private String reason;

    private String sourceType;

    private Long sourceId;

    private LocalDateTime createdAt;
}
