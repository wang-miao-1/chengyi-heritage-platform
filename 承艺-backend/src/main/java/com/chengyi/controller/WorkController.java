package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CreateWorkRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.WorkVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.VisitStatsService;
import com.chengyi.service.WorkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "作品展厅")
@Validated
@RestController
@RequestMapping("/works")
public class WorkController {

    private final WorkService workService;
    private final VisitStatsService visitStatsService;

    public WorkController(WorkService workService, VisitStatsService visitStatsService) {
        this.workService = workService;
        this.visitStatsService = visitStatsService;
    }

    @Operation(summary = "创建作品，默认进入待审核")
    @PostMapping
    public Result<WorkVO> create(@Valid @RequestBody CreateWorkRequest request) {
        return Result.ok(workService.create(UserContext.require().id(), request));
    }

    @PublicApi
    @Operation(summary = "公开数字展厅，仅返回审核通过作品")
    @GetMapping
    public Result<PageResult<WorkVO>> gallery(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) Long archiveId,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String keyword) {
        return Result.ok(workService.gallery(page, size, archiveId, tag, keyword));
    }

    @PublicApi
    @Operation(summary = "各作品标签的实际数量")
    @GetMapping("/tag-counts")
    public Result<java.util.Map<String, Long>> tagCounts() {
        return Result.ok(workService.tagCounts());
    }

    @Operation(summary = "我的作品")
    @GetMapping("/mine")
    public Result<PageResult<WorkVO>> mine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return Result.ok(workService.mine(UserContext.require().id(), page, size));
    }

    @PublicApi
    @Operation(summary = "作品详情，包含工艺故事与作者公开信息")
    @GetMapping("/{id}")
    public Result<WorkVO> detail(@PathVariable @Positive Long id, HttpServletRequest request) {
        WorkVO detail = workService.detail(id, UserContext.get());
        if ("APPROVED".equals(detail.status())) {
            visitStatsService.recordContent("WORK", id, request);
        }
        return Result.ok(detail);
    }

    @Operation(summary = "编辑作品，作者编辑后重新进入审核")
    @PutMapping("/{id}")
    public Result<WorkVO> update(@PathVariable @Positive Long id,
                                 @Valid @RequestBody CreateWorkRequest request) {
        return Result.ok(workService.update(id, UserContext.require(), request));
    }

    @Operation(summary = "删除作品，仅作者或管理员")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        workService.delete(id, UserContext.require());
        return Result.ok();
    }
}
