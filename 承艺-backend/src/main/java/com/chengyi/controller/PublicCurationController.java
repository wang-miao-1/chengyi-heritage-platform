package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PublicCurationDetailVO;
import com.chengyi.dto.PublicCurationSummaryVO;
import com.chengyi.security.PublicApi;
import com.chengyi.service.CurationService;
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

@PublicApi
@Tag(name = "公开专题策展")
@Validated
@RestController
@RequestMapping("/public/curations")
public class PublicCurationController {
    private final CurationService curationService;

    public PublicCurationController(CurationService curationService) {
        this.curationService = curationService;
    }

    @Operation(summary = "已发布策展分页，仅返回公开摘要")
    @GetMapping
    public Result<PageResult<PublicCurationSummaryVO>> page(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return Result.ok(curationService.publicPage(page, size));
    }

    @Operation(summary = "已发布策展详情，过滤未审核或已下架作品")
    @GetMapping("/{id}")
    public Result<PublicCurationDetailVO> detail(@PathVariable @Positive Long id) {
        return Result.ok(curationService.publicDetail(id));
    }
}
