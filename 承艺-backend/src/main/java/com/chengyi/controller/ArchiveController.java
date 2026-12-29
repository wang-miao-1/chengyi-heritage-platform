package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ArchiveVO;
import com.chengyi.dto.CreateArchiveRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.ArchiveService;
import com.chengyi.service.VisitStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "非遗档案")
@Validated
@RestController
@RequestMapping("/archives")
public class ArchiveController {

    private final ArchiveService archiveService;
    private final VisitStatsService visitStatsService;

    public ArchiveController(ArchiveService archiveService, VisitStatsService visitStatsService) {
        this.archiveService = archiveService;
        this.visitStatsService = visitStatsService;
    }

    @PublicApi
    @Operation(summary = "公开档案分页，支持分类后代、标签、地区、传承人与排序")
    @GetMapping
    public Result<PageResult<ArchiveVO>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String craftType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) Long masterId,
            @RequestParam(defaultValue = "latest") String sort) {
        return Result.ok(archiveService.page(page, size, craftType, keyword, categoryId,
                tag, region, masterId, sort));
    }

    @PublicApi
    @Operation(summary = "已发布档案实际使用中的标签")
    @GetMapping("/tags")
    public Result<List<String>> tags() {
        return Result.ok(archiveService.usedTags());
    }

    @Operation(summary = "我创建的档案")
    @GetMapping("/mine")
    public Result<PageResult<ArchiveVO>> mine(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return Result.ok(archiveService.mine(UserContext.require(), status, page, size));
    }

    @PublicApi
    @Operation(summary = "同技艺、地区或传承人的相关推荐")
    @GetMapping("/{id}/related")
    public Result<List<ArchiveVO>> related(@PathVariable @Positive Long id,
                                           @RequestParam(defaultValue = "6") int limit) {
        return Result.ok(archiveService.related(id, limit));
    }

    @PublicApi
    @Operation(summary = "档案详情，未发布内容仅作者或管理员可见")
    @GetMapping("/{id}")
    public Result<ArchiveVO> detail(@PathVariable @Positive Long id, HttpServletRequest request) {
        ArchiveVO detail = archiveService.detail(id, UserContext.get());
        if ("PUBLISHED".equals(detail.status())) {
            visitStatsService.recordContent("ARCHIVE", id, request);
        }
        return Result.ok(detail);
    }

    @Operation(summary = "传承人或管理员创建档案草稿")
    @PostMapping
    public Result<ArchiveVO> create(@Valid @RequestBody CreateArchiveRequest request) {
        return Result.ok(archiveService.create(UserContext.require(), request));
    }

    @Operation(summary = "编辑档案，传承人编辑后需重新送审")
    @PutMapping("/{id}")
    public Result<ArchiveVO> update(@PathVariable @Positive Long id,
                                    @Valid @RequestBody CreateArchiveRequest request) {
        return Result.ok(archiveService.update(id, UserContext.require(), request));
    }

    @Operation(summary = "提交档案审核")
    @PostMapping("/{id}/submit")
    public Result<ArchiveVO> submit(@PathVariable @Positive Long id) {
        return Result.ok(archiveService.submit(id, UserContext.require()));
    }

    @Operation(summary = "删除档案，仅作者或管理员")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        archiveService.delete(id, UserContext.require());
        return Result.ok();
    }
}
