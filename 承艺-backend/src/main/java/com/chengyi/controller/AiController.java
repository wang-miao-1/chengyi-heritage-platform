package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AiTaskVO;
import com.chengyi.dto.PageResult;
import com.chengyi.ratelimit.RateLimit;
import com.chengyi.security.UserContext;
import com.chengyi.service.AiReviewService;
import com.chengyi.service.AiStudioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * AiController —— AI 点评接口
 */
@Tag(name = "AI 点评")
@RestController
@RequestMapping("/ai")
public class AiController {

    private final AiReviewService aiReviewService;
    private final AiStudioService aiStudioService;

    public AiController(AiReviewService aiReviewService, AiStudioService aiStudioService) {
        this.aiReviewService = aiReviewService;
        this.aiStudioService = aiStudioService;
    }

    @Operation(summary = "发起点评任务，返回 taskId")
    @RateLimit("review")
    @PostMapping("/reviews")
    public Result<Long> start(@RequestParam Long workId) {
        return Result.ok(aiReviewService.start(UserContext.require().id(), workId));
    }

    @Operation(summary = "查询任务状态与结果")
    @GetMapping("/tasks/{id}")
    public Result<AiTaskVO> task(@PathVariable Long id) {
        var user = UserContext.require();
        return Result.ok(aiReviewService.getTask(id, user.id(), "ADMIN".equals(user.role())));
    }

    @Operation(summary = "我的点评记录")
    @GetMapping("/tasks/mine")
    public Result<PageResult<AiTaskVO>> mine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long workId,
            @RequestParam(required = false) String taskType) {
        return Result.ok(aiReviewService.mine(UserContext.require().id(), page, size, workId, taskType));
    }

    @Operation(summary = "重试失败任务，仍在异步线程执行")
    @PostMapping("/tasks/{id}/retry")
    public Result<Long> retry(@PathVariable Long id) {
        Long userId = UserContext.require().id();
        aiStudioService.retry(userId, id);
        return Result.ok(id);
    }
}
