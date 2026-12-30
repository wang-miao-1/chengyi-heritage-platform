package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * User —— 用户实体，对应 app_user 表
 * 密码字段始终存 BCrypt 密文，禁止以明文写库或返回给前端
 */
@Data
@TableName("app_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String phone;

    @JsonIgnore
    private String password;

    /** 0 / 1 —— V7 migration 是 TINYINT */
    private Integer phoneVerified;

    private String bio;

    private String nickname;

    /** LEARNER / MASTER / ADMIN */
    private String role;

    private String avatarUrl;

    /** ACTIVE / INACTIVE */
    private String status;

    /** 累计积分，由积分服务原子更新，普通资料更新不会覆盖 */
    private Integer points;

    /** 等级 1~10，按积分区间自动计算 */
    private Integer level;

    /** 令牌版本，仅允许安全事件通过原子 SQL 递增，避免普通资料更新覆盖 */
    @JsonIgnore
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Long tokenVersion;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
