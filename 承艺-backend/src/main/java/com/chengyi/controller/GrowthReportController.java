package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.GrowthReportVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.GrowthReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "个人成长报告")
@RestController
@RequestMapping("/learning")
public class GrowthReportController {
    private final GrowthReportService growthReportService;

    public GrowthReportController(GrowthReportService growthReportService) {
        this.growthReportService = growthReportService;
    }

    @Operation(summary = "当前用户的客观学习数据与规则化建议")
    @GetMapping("/growth-report")
    public Result<GrowthReportVO> report() {
        return Result.ok(growthReportService.report(UserContext.require().id()));
    }
}
