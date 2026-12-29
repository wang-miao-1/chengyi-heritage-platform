package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.BookingVO;
import com.chengyi.dto.CreateBookingRequest;
import com.chengyi.security.UserContext;
import com.chengyi.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "传承人预约")
@RestController
@RequestMapping("/bookings")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Operation(summary = "用户预约下单")
    @PostMapping
    public Result<BookingVO> create(@Valid @RequestBody CreateBookingRequest request) {
        return Result.ok(bookingService.createBooking(UserContext.require().id(), request));
    }

    @Operation(summary = "我的预约")
    @GetMapping("/mine")
    public Result<List<BookingVO>> mine() {
        return Result.ok(bookingService.myBookings(UserContext.require().id()));
    }

    @Operation(summary = "传承人预约日程")
    @GetMapping("/master")
    public Result<List<BookingVO>> masterSchedule() {
        return Result.ok(bookingService.masterSchedule(UserContext.require()));
    }

    @Operation(summary = "确认预约")
    @PutMapping("/{bookingId}/confirm")
    public Result<BookingVO> confirm(@PathVariable Long bookingId) {
        return Result.ok(bookingService.confirm(bookingId, UserContext.require()));
    }

    @Operation(summary = "完成预约")
    @PutMapping("/{bookingId}/complete")
    public Result<BookingVO> complete(@PathVariable Long bookingId) {
        return Result.ok(bookingService.complete(bookingId, UserContext.require()));
    }

    @Operation(summary = "取消预约")
    @PutMapping("/{bookingId}/cancel")
    public Result<BookingVO> cancel(@PathVariable Long bookingId) {
        return Result.ok(bookingService.cancel(bookingId, UserContext.require()));
    }
}
