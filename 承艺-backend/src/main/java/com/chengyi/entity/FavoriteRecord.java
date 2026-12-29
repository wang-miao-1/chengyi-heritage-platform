package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * FavoriteRecord —— 收藏记录，对应 favorite_record 表
 */
@Data
@TableName("favorite_record")
public class FavoriteRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** POST / WORK / ARCHIVE */
    private String targetType;

    private Long targetId;

    private Long folderId;

    private LocalDateTime createdAt;
}
