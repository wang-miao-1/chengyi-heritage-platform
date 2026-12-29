package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.OperationConfigVO;
import com.chengyi.dto.PageVisitRequest;
import com.chengyi.entity.OperationPlacement;
import com.chengyi.security.PublicApi;
import com.chengyi.service.AdminOperationsService;
import com.chengyi.service.VisitStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@PublicApi
@Tag(name = "公开运营配置")
@RestController
@RequestMapping("/operations")
public class OperationController {

    private final AdminOperationsService operationsService;
    private final VisitStatsService visitStatsService;

    public OperationController(AdminOperationsService operationsService,
                               VisitStatsService visitStatsService) {
        this.operationsService = operationsService;
        this.visitStatsService = visitStatsService;
    }

    @Operation(summary = "读取当前生效且内容公开的 Banner/推荐位")
    @GetMapping("/placements")
    public Result<List<OperationPlacement>> placements(
            @RequestParam(defaultValue = "HOME_BANNER") String position) {
        return Result.ok(operationsService.publicPlacements(position));
    }

    @Operation(summary = "仅读取管理员标记为公开的运营配置")
    @GetMapping("/configs")
    public Result<List<OperationConfigVO>> configs() {
        return Result.ok(operationsService.publicConfigs());
    }

    @Operation(summary = "记录真实站内页面访问，游客身份仅以摘要保存")
    @PostMapping("/visits")
    public Result<Void> visit(@Valid @RequestBody PageVisitRequest page, HttpServletRequest request) {
        visitStatsService.recordPage(page.path(), request);
        return Result.ok();
    }
}
