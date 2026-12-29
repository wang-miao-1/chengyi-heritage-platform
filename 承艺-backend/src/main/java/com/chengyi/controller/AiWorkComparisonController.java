package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.AiWorkComparisonVO;
import com.chengyi.security.UserContext;
import com.chengyi.service.AiWorkComparisonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI 作品版本对比")
@Validated
@RestController
@RequestMapping("/ai/reviews")
public class AiWorkComparisonController {
    private final AiWorkComparisonService comparisonService;

    public AiWorkComparisonController(AiWorkComparisonService comparisonService) {
        this.comparisonService = comparisonService;
    }

    @Operation(summary = "对比当前用户两个作品的最近一次成功 AI 点评")
    @GetMapping("/compare")
    public Result<AiWorkComparisonVO> compare(@RequestParam @Positive Long baseWorkId,
                                              @RequestParam @Positive Long targetWorkId) {
        return Result.ok(comparisonService.compare(UserContext.require().id(), baseWorkId, targetWorkId));
    }
}
