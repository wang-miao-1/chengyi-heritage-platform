package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.DailyKnowledgeVO;
import com.chengyi.security.PublicApi;
import com.chengyi.service.DailyKnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 每日非遗知识 */
@Tag(name = "每日知识")
@RestController
@RequestMapping("/daily-knowledge")
public class DailyKnowledgeController {

    private final DailyKnowledgeService knowledgeService;

    public DailyKnowledgeController(DailyKnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @PublicApi
    @Operation(summary = "今日知识")
    @GetMapping("/today")
    public Result<DailyKnowledgeVO> today() {
        return Result.ok(knowledgeService.today());
    }

    @PublicApi
    @Operation(summary = "知识列表")
    @GetMapping
    public Result<List<DailyKnowledgeVO>> list(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(knowledgeService.list(limit));
    }
}
