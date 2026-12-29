package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ContentAppealVO;
import com.chengyi.dto.CreateContentAppealRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.security.UserContext;
import com.chengyi.service.ContentAppealService;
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

@Tag(name = "内容审核申诉")
@Validated
@RestController
@RequestMapping("/appeals")
public class ContentAppealController {

    private final ContentAppealService appealService;

    public ContentAppealController(ContentAppealService appealService) {
        this.appealService = appealService;
    }

    @Operation(summary = "对自己的已驳回作品、课程或档案提交申诉")
    @PostMapping
    public Result<ContentAppealVO> create(@Valid @RequestBody CreateContentAppealRequest request) {
        return Result.ok(appealService.create(UserContext.require().id(), request));
    }

    @Operation(summary = "当前用户提交的申诉分页")
    @GetMapping("/mine")
    public Result<PageResult<ContentAppealVO>> mine(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Result.ok(appealService.mine(UserContext.require().id(), page, size));
    }
}
