package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ContentAppealVO;
import com.chengyi.dto.HandleContentAppealRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.security.RequireAdmin;
import com.chengyi.security.UserContext;
import com.chengyi.service.ContentAppealService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RequireAdmin
@Tag(name = "后台申诉复审")
@Validated
@RestController
@RequestMapping("/admin/appeals")
public class AdminContentAppealController {

    private final ContentAppealService appealService;

    public AdminContentAppealController(ContentAppealService appealService) {
        this.appealService = appealService;
    }

    @Operation(summary = "管理员按状态与目标筛选申诉")
    @GetMapping
    public Result<PageResult<ContentAppealVO>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) @Positive Long targetId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Result.ok(appealService.adminPage(status, targetType, targetId, page, size));
    }

    @Operation(summary = "处理待处理申诉，接受后目标重新进入审核")
    @PutMapping("/{id}/handle")
    public Result<ContentAppealVO> handle(@PathVariable @Positive Long id,
                                          @Valid @RequestBody HandleContentAppealRequest request) {
        return Result.ok(appealService.handle(id, UserContext.require().id(), request));
    }
}
