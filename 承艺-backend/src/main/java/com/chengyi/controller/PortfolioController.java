package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PortfolioVO;
import com.chengyi.dto.WorkVO;
import com.chengyi.security.PublicApi;
import com.chengyi.service.PortfolioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "公开成长档案")
@Validated
@RestController
@RequestMapping("/portfolio")
public class PortfolioController {
    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @PublicApi
    @GetMapping("/{userId}")
    @Operation(summary = "公开成长档案：作品、统计与徽章")
    public Result<PortfolioVO> portfolio(
            @PathVariable @Positive Long userId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return Result.ok(portfolioService.portfolio(userId, page, size));
    }

    @PublicApi
    @GetMapping("/{userId}/works")
    @Operation(summary = "公开成长档案的作品分页")
    public Result<PageResult<WorkVO>> works(
            @PathVariable @Positive Long userId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return Result.ok(portfolioService.works(userId, page, size));
    }
}
