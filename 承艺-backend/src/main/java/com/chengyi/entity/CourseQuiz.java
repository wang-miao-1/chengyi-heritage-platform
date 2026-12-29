package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("course_quiz")
public class CourseQuiz {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long courseId;
    private String title;
    private Integer passScore;
    /** DRAFT / PUBLISHED */
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
