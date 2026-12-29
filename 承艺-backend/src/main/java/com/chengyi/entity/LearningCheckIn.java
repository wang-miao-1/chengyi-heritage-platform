package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("learning_check_in")
public class LearningCheckIn {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long courseId;
    private Long chapterId;
    private LocalDate checkInDate;
    private Integer durationMinutes;
    private String reflection;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
