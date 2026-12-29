package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ContentReportVO;
import com.chengyi.dto.HandleContentReportRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.security.RequireAdmin;
import com.chengyi.security.UserContext;
import com.chengyi.service.ContentReportService;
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
@Tag(name = "后台举报处理")
@Validated
@RestController
@RequestMapping("/admin/reports")
public class AdminContentReportController {

    private final ContentReportService reportService;

    public AdminContentReportController(ContentReportService reportService) {
        this.reportService = reportService;
    }

    @Operation(summary = "管理员按状态与目标筛选举报")
    @GetMapping
    public Result<PageResult<ContentReportVO>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) @Positive Long targetId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Result.ok(reportService.adminPage(status, targetType, targetId, page, size));
    }

    @Operation(summary = "处理待处理举报并填写处理意见")
    @PutMapping("/{id}/handle")
    public Result<ContentReportVO> handle(@PathVariable @Positive Long id,
                                          @Valid @RequestBody HandleContentReportRequest request) {
        return Result.ok(reportService.handle(id, UserContext.require().id(), request));
    }
}
