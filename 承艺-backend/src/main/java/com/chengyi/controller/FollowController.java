package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.FollowStatsVO;
import com.chengyi.dto.FollowToggleRequest;
import com.chengyi.dto.FollowUserVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.FollowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 关注与粉丝 */
@Tag(name = "关注")
@RestController
@RequestMapping("/follows")
public class FollowController {

    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @Operation(summary = "切换关注")
    @PostMapping
    public Result<FollowStatsVO> toggle(@Valid @RequestBody FollowToggleRequest request) {
        return Result.ok(followService.toggleFollow(UserContext.require().id(), request.followingId()));
    }

    @Operation(summary = "查询某用户关注统计")
    @GetMapping("/{userId}/stats")
    public Result<FollowStatsVO> stats(@PathVariable Long userId) {
        Long currentId = UserContext.get() == null ? null : UserContext.get().id();
        return Result.ok(followService.stats(currentId, userId));
    }

    @Operation(summary = "某用户的粉丝列表")
    @GetMapping("/{userId}/followers")
    public Result<List<FollowUserVO>> followers(@PathVariable Long userId) {
        return Result.ok(followService.followers(userId));
    }

    @Operation(summary = "某用户关注的人")
    @GetMapping("/{userId}/following")
    public Result<List<FollowUserVO>> following(@PathVariable Long userId) {
        return Result.ok(followService.following(userId));
    }
}
