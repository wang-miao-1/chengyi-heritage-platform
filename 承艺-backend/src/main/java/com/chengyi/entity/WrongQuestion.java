package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("wrong_question")
public class WrongQuestion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long courseId;
    private Long quizId;
    private Long questionId;
    /** ACTIVE / MASTERED */
    private String status;
    private Integer wrongCount;
    private Integer retryCount;
    private LocalDateTime lastWrongAt;
    private LocalDateTime masteredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
