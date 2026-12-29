package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * HeritageQuizRecord —— 非遗答题记录，对应 heritage_quiz_record 表
 */
@Data
@TableName("heritage_quiz_record")
public class HeritageQuizRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long questionId;

    private String selectedOption;

    private Integer isCorrect;

    private LocalDateTime createdAt;
}
