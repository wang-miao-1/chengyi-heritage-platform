package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * HeritageQuizQuestion —— 非遗答题闯关题目，对应 heritage_quiz_question 表
 */
@Data
@TableName("heritage_quiz_question")
public class HeritageQuizQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String category;

    private String question;

    private String optionA;

    private String optionB;

    private String optionC;

    private String optionD;

    /** A / B / C / D */
    private String correctOption;

    private String explanation;

    /** EASY / MEDIUM / HARD */
    private String difficulty;

    /** DRAFT / PUBLISHED */
    private String status;

    private LocalDateTime createdAt;
}
