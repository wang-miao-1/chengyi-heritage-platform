package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("content_appeal")
public class ContentAppeal {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long appellantId;

    private String targetType;

    private Long targetId;

    private String reason;

    /** 证据链接以 JSON 数组持久化。 */
    private String evidenceUrls;

    private String status;

    private String handleRemark;

    private Long handledBy;

    private LocalDateTime handledAt;

    /** 仅 PENDING 时等于 appellantId，用于数据库唯一约束；处理后置空。 */
    private Long pendingAppellantId;

    private LocalDateTime createdAt;
}
