package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * CraftCategory —— 技艺分类，对应 craft_category 表
 */
@Data
@TableName("craft_category")
public class CraftCategory {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父分类 id，一级分类为 null */
    private Long parentId;

    private String name;

    /** 1 大类 / 2 子类 */
    private Integer level;

    private Integer sort;

    private Integer enabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
