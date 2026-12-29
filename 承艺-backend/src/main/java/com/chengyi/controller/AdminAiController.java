package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AdminAiTaskVO;
import com.chengyi.dto.AiQuotaUpdateRequest;
import com.chengyi.dto.AiQuotaVO;
import com.chengyi.dto.PageResult;
import com.chengyi.security.RequireAdmin;
import com.chengyi.service.AdminAiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RequireAdmin
@Tag(name = "后台 AI 管理")
@RestController
@RequestMapping("/admin/ai")
public class AdminAiController {

    private final AdminAiService adminAiService;

    public AdminAiController(AdminAiService adminAiService) {
        this.adminAiService = adminAiService;
    }

    @Operation(summary = "AI 每日配额")
    @GetMapping("/quota")
    public Result<AiQuotaVO> quota() {
        return Result.ok(adminAiService.getQuota());
    }

    @Operation(summary = "更新 AI 每日配额")
    @PutMapping("/quota")
    public Result<AiQuotaVO> updateQuota(@Valid @RequestBody AiQuotaUpdateRequest request) {
        return Result.ok(adminAiService.updateQuota(request.dailyQuota()));
    }

    @Operation(summary = "AI 调用日志")
    @GetMapping("/tasks")
    public Result<PageResult<AdminAiTaskVO>> tasks(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String taskType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(adminAiService.tasks(userId, taskType, status, page, size));
    }
}
