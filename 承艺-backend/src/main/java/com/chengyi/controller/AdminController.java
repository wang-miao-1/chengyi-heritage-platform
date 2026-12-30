package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AdminStats;
import com.chengyi.dto.AdminUserVO;
import com.chengyi.dto.AiTaskVO;
import com.chengyi.dto.AuditRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.RoleUpdateRequest;
import com.chengyi.dto.StatusUpdateRequest;
import com.chengyi.dto.WorkVO;
import com.chengyi.security.RequireAdmin;
import com.chengyi.security.UserContext;
import com.chengyi.service.AdminService;
import com.chengyi.service.AiReviewService;
import com.chengyi.service.WorkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * AdminController —— 后台管理与审核
 * 整类标注 @RequireAdmin，非管理员一律 403
 */
@RequireAdmin
@Tag(name = "后台管理")
@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;
    private final WorkService workService;
    private final AiReviewService aiReviewService;

    public AdminController(AdminService adminService, WorkService workService,
                           AiReviewService aiReviewService) {
        this.adminService = adminService;
        this.workService = workService;
        this.aiReviewService = aiReviewService;
    }

    @Operation(summary = "看板统计")
    @GetMapping("/stats")
    public Result<AdminStats> stats() {
        return Result.ok(adminService.stats());
    }

    @Operation(summary = "作品审核列表")
    @GetMapping("/works")
    public Result<PageResult<WorkVO>> works(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return Result.ok(workService.adminPage(status, page, size));
    }

    @Operation(summary = "审核作品")
    @PutMapping("/works/{id}/audit")
    public Result<WorkVO> audit(@PathVariable Long id, @Valid @RequestBody AuditRequest request) {
        return Result.ok(workService.audit(id, UserContext.require().id(),
                request.approved(), request.remark()));
    }

    @Operation(summary = "AI 调用日志")
    @GetMapping("/ai-tasks")
    public Result<PageResult<AiTaskVO>> aiTasks(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(aiReviewService.adminPage(status, page, size));
    }

    @Operation(summary = "用户列表（分页，按注册时间倒序）")
    @GetMapping("/users")
    public Result<PageResult<AdminUserVO>> users(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(adminService.userPage(page, size));
    }

    @Operation(summary = "修改用户角色")
    @PutMapping("/users/{id}/role")
    public Result<Void> updateRole(@PathVariable Long id,
                                   @Valid @RequestBody RoleUpdateRequest request) {
        adminService.updateRole(id, request.role());
        return Result.ok();
    }

    @Operation(summary = "修改用户状态")
    @PutMapping("/users/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody StatusUpdateRequest request) {
        adminService.updateStatus(id, request.status());
        return Result.ok();
    }
}
