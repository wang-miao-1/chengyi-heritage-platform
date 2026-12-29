package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.RewardRequest;
import com.chengyi.dto.RewardVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.RewardService;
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

/** 作品打赏 */
@Tag(name = "作品打赏")
@RestController
@RequestMapping("/rewards")
public class RewardController {

    private final RewardService rewardService;

    public RewardController(RewardService rewardService) {
        this.rewardService = rewardService;
    }

    @Operation(summary = "打赏作品（使用积分）")
    @PostMapping
    public Result<RewardVO> reward(@Valid @RequestBody RewardRequest request) {
        return Result.ok(rewardService.reward(UserContext.require().id(), request));
    }

    @Operation(summary = "某作品收到的打赏列表")
    @GetMapping("/work/{workId}")
    public Result<List<RewardVO>> byWork(@PathVariable Long workId) {
        return Result.ok(rewardService.byWork(workId));
    }

    @Operation(summary = "某作品打赏总额")
    @GetMapping("/work/{workId}/total")
    public Result<Integer> totalByWork(@PathVariable Long workId) {
        return Result.ok(rewardService.totalByWork(workId));
    }

    @Operation(summary = "我发出的打赏")
    @GetMapping("/sent")
    public Result<List<RewardVO>> sent() {
        return Result.ok(rewardService.sent(UserContext.require().id()));
    }

    @Operation(summary = "我收到的打赏")
    @GetMapping("/received")
    public Result<List<RewardVO>> received() {
        return Result.ok(rewardService.received(UserContext.require().id()));
    }
}
