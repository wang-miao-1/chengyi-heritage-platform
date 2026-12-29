package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ContentReportVO;
import com.chengyi.dto.CreateContentReportRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.security.UserContext;
import com.chengyi.service.ContentReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容举报")
@Validated
@RestController
@RequestMapping("/reports")
public class ContentReportController {

    private final ContentReportService reportService;

    public ContentReportController(ContentReportService reportService) {
        this.reportService = reportService;
    }

    @Operation(summary = "举报档案、作品、课程或动态")
    @PostMapping
    public Result<ContentReportVO> create(@Valid @RequestBody CreateContentReportRequest request) {
        return Result.ok(reportService.create(UserContext.require().id(), request));
    }

    @Operation(summary = "当前用户提交的举报分页")
    @GetMapping("/mine")
    public Result<PageResult<ContentReportVO>> mine(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Result.ok(reportService.mine(UserContext.require().id(), page, size));
    }
}
