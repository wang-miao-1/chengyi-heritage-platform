package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.LeaderboardEntryVO;
import com.chengyi.security.PublicApi;
import com.chengyi.service.LeaderboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 排行榜 */
@Tag(name = "排行榜")
@RestController
@RequestMapping("/leaderboards")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @PublicApi
    @Operation(summary = "积分榜")
    @GetMapping("/points")
    public Result<List<LeaderboardEntryVO>> points(@RequestParam(defaultValue = "20") int limit) {
        return Result.ok(leaderboardService.points(limit));
    }

    @PublicApi
    @Operation(summary = "作品榜")
    @GetMapping("/works")
    public Result<List<LeaderboardEntryVO>> works(@RequestParam(defaultValue = "20") int limit) {
        return Result.ok(leaderboardService.works(limit));
    }

    @PublicApi
    @Operation(summary = "粉丝榜")
    @GetMapping("/followers")
    public Result<List<LeaderboardEntryVO>> followers(@RequestParam(defaultValue = "20") int limit) {
        return Result.ok(leaderboardService.followers(limit));
    }
}
