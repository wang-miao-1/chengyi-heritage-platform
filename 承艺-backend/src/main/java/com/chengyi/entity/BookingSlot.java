package com.chengyi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@TableName("booking_slot")
public class BookingSlot {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long masterUserId;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer capacity;
    private Integer booked;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
