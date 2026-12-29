package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("quiz_attempt")
public class QuizAttempt {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quizId;
    private Long userId;
    private BigDecimal score;
    private Integer correctCount;
    private Integer questionCount;
    private Boolean passed;
    private LocalDateTime submittedAt;
}
