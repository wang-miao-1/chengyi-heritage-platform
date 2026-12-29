package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.LearningPlanRequest;
import com.chengyi.dto.LearningPlanVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.LearningPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "学习计划")
@RestController
@RequestMapping("/learning/plans")
public class LearningPlanController {
    private final LearningPlanService planService;

    public LearningPlanController(LearningPlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    @Operation(summary = "当前用户学习计划；current 为本周，history 为本周之前，all 为全部")
    public Result<List<LearningPlanVO>> plans(@RequestParam(defaultValue = "all") String scope) {
        return Result.ok(planService.list(UserContext.require().id(), scope));
    }

    @PostMapping
    @Operation(summary = "创建当前或未来周的课程学习目标")
    public Result<LearningPlanVO> create(@Valid @RequestBody LearningPlanRequest request) {
        return Result.ok(planService.create(UserContext.require().id(), request));
    }

    @GetMapping("/{id}")
    public Result<LearningPlanVO> detail(@PathVariable Long id) {
        return Result.ok(planService.get(UserContext.require().id(), id));
    }

    @PutMapping("/{id}")
    public Result<LearningPlanVO> update(@PathVariable Long id, @Valid @RequestBody LearningPlanRequest request) {
        return Result.ok(planService.update(UserContext.require().id(), id, request));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "取消学习计划并保留历史；重复取消返回原计划")
    public Result<LearningPlanVO> cancel(@PathVariable Long id) {
        return Result.ok(planService.cancel(UserContext.require().id(), id));
    }
}
