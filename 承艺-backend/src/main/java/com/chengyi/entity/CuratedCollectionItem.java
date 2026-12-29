package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("curated_collection_item")
public class CuratedCollectionItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long collectionId;

    private Long workId;

    private String note;

    private Integer sortOrder;

    private LocalDateTime createdAt;
}
