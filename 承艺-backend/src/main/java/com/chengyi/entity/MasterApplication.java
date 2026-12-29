package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * MasterApplication —— 传承人申请，对应 master_application 表
 */
@Data
@TableName("master_application")
public class MasterApplication {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String realName;

    private String craftType;

    private String bio;

    /** JSON 字符串，存储代表作品 URL 数组 */
    private String workUrls;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    private String reviewRemark;

    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    private LocalDateTime createdAt;
}
