package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DailyKnowledge —— 每日非遗知识，对应 daily_knowledge 表
 */
@Data
@TableName("daily_knowledge")
public class DailyKnowledge {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String content;

    private String category;

    private LocalDate publishDate;

    /** DRAFT / PUBLISHED */
    private String status;

    private LocalDateTime createdAt;
}
