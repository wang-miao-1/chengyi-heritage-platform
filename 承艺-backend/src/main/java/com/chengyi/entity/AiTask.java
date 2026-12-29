package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AiTask —— AI 点评任务，对应 ai_task 表
 * 状态机：PENDING → RUNNING → SUCCESS / FAILED / CANCELED
 */
@Data
@TableName("ai_task")
public class AiTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long workId;

    private Long archiveId;

    private String craftType;

    private String inputSha256;

    /** REVIEW / RECOGNIZE */
    private String taskType;

    private String provider;

    private String model;

    private String inputUrl;

    private String requestJson;

    private String outputText;

    private String resultJson;

    private String status;

    private String errorMsg;

    private Integer durationMs;

    private Integer tokens;

    private Integer retryCount;

    /** 提示词/评分规则版本，回放时只接受同版本结果 */
    private Integer promptVersion;

    private String idempotencyKey;

    private LocalDate quotaDate;

    /** NONE / RESERVED / CONSUMED / RELEASED */
    private String quotaState;

    private Boolean retryable;

    private LocalDateTime createdAt;

    private LocalDateTime finishedAt;
}
