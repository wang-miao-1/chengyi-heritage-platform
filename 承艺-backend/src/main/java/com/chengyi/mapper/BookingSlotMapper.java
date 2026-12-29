package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.BookingSlot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalTime;

@Mapper
public interface BookingSlotMapper extends BaseMapper<BookingSlot> {
    @Select("SELECT * FROM booking_slot WHERE id = #{slotId} FOR UPDATE")
    BookingSlot lockSlot(@Param("slotId") Long slotId);

    @Select("SELECT id FROM app_user WHERE id = #{masterUserId} FOR UPDATE")
    Long lockMaster(@Param("masterUserId") Long masterUserId);

    @Update("UPDATE booking_slot SET slot_date = #{slotDate}, start_time = #{startTime}, " +
            "end_time = #{endTime}, capacity = #{capacity} WHERE id = #{slotId}")
    int updateEditableFields(@Param("slotId") Long slotId,
                             @Param("slotDate") LocalDate slotDate,
                             @Param("startTime") LocalTime startTime,
                             @Param("endTime") LocalTime endTime,
                             @Param("capacity") Integer capacity);

    @Update("UPDATE booking_slot SET booked = booked + 1 " +
            "WHERE id = #{slotId} AND booked < capacity")
    int increaseBooked(@Param("slotId") Long slotId);

    @Update("UPDATE booking_slot SET booked = booked - 1 WHERE id = #{slotId} AND booked > 0")
    int decreaseBooked(@Param("slotId") Long slotId);
}
