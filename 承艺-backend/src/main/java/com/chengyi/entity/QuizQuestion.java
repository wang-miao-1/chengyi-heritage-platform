package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("quiz_question")
public class QuizQuestion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quizId;
    /** SINGLE / MULTIPLE / TRUE_FALSE */
    private String questionType;
    private String stem;
    private String optionsJson;
    private String correctOptionsJson;
    private String explanation;
    private Integer seq;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
