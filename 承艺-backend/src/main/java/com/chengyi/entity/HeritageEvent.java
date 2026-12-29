package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * HeritageEvent —— 非遗文化日历事件，对应 heritage_event 表
 */
@Data
@TableName("heritage_event")
public class HeritageEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private LocalDate eventDate;

    private String description;

    /** FESTIVAL / CEREMONY / EXHIBITION / WORKSHOP */
    private String category;

    private String coverUrl;

    private String location;

    /** DRAFT / PUBLISHED */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
