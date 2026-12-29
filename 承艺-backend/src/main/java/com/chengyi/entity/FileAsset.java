package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * FileAsset —— 上传文件元信息，对应 file_asset 表
 */
@Data
@TableName("file_asset")
public class FileAsset {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ownerId;

    /** 本地相对路径 */
    private String path;

    /** 对外访问地址 */
    private String url;

    private String mime;

    private Long size;

    /** 内容 SHA-256，用于去重与回放 */
    private String sha256;

    /** 1 公开可读 / 0 仅归属者 */
    private Integer isPublic;

    private LocalDateTime createdAt;
}
