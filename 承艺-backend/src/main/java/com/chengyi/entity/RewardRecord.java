package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * RewardRecord —— 作品打赏记录，对应 reward_record 表
 */
@Data
@TableName("reward_record")
public class RewardRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long senderId;

    private Long receiverId;

    private Long workId;

    private Integer amount;

    private String message;

    private LocalDateTime createdAt;
}
