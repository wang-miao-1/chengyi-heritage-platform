package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Archive —— 非遗档案，对应 archive 表
 * 工序步骤已拆表，详情接口单独查询 archive_step
 */
@Data
@TableName("archive")
public class Archive {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long categoryId;

    private String name;

    /** 剪纸 / 刺绣 */
    private String craftType;

    private String intro;

    private String richContent;

    private String history;

    /** 工具材料说明 */
    private String toolsMaterial;

    private String region;

    private String heritageLevel;

    private String coverUrl;

    private String coverVideoUrl;

    /** 图集与视频切片均以 JSON 数组持久化。 */
    private String galleryUrls;

    private String videoClips;

    /** 标签，逗号分隔 */
    private String tags;

    /** DRAFT / PENDING / PUBLISHED / REJECTED */
    private String status;

    private String reviewRemark;

    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    private Long viewCount;

    private Long createdBy;

    private Long masterId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
