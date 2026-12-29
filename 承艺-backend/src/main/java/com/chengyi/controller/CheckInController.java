package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CheckInRecordVO;
import com.chengyi.dto.CheckInStatusVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.CheckInService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 每日签到 */
@Tag(name = "每日签到")
@RestController
@RequestMapping("/checkins")
public class CheckInController {

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @Operation(summary = "今日签到")
    @PostMapping
    public Result<CheckInStatusVO> checkIn() {
        return Result.ok(checkInService.checkIn(UserContext.require().id()));
    }

    @Operation(summary = "签到状态")
    @GetMapping("/status")
    public Result<CheckInStatusVO> status() {
        return Result.ok(checkInService.status(UserContext.require().id()));
    }

    @Operation(summary = "按月查看签到记录")
    @GetMapping("/calendar")
    public Result<List<CheckInRecordVO>> calendar(@RequestParam int year, @RequestParam int month) {
        return Result.ok(checkInService.calendar(UserContext.require().id(), year, month));
    }
}
