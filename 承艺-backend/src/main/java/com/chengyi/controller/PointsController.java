package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.BadgeVO;
import com.chengyi.dto.PointLogVO;
import com.chengyi.dto.PointsOverviewVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.PointsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 积分与勋章 */
@Tag(name = "积分勋章")
@RestController
@RequestMapping("/points")
public class PointsController {

    private final PointsService pointsService;

    public PointsController(PointsService pointsService) {
        this.pointsService = pointsService;
    }

    @Operation(summary = "我的积分与等级概览")
    @GetMapping("/overview")
    public Result<PointsOverviewVO> overview() {
        return Result.ok(pointsService.overview(UserContext.require().id()));
    }

    @Operation(summary = "我的勋章墙")
    @GetMapping("/badges")
    public Result<List<BadgeVO>> badges() {
        return Result.ok(pointsService.badges(UserContext.require().id()));
    }

    @Operation(summary = "我的积分变动记录")
    @GetMapping("/logs")
    public Result<List<PointLogVO>> logs() {
        return Result.ok(pointsService.logs(UserContext.require().id()));
    }
}
