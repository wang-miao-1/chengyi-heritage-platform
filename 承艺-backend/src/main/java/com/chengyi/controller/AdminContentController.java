package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.ArchiveVO;
import com.chengyi.dto.ContentAuditRequest;
import com.chengyi.dto.OperationConfigRequest;
import com.chengyi.dto.OperationsStatsVO;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.PlacementRequest;
import com.chengyi.dto.PostVO;
import com.chengyi.dto.PostVisibilityRequest;
import com.chengyi.dto.TagRequest;
import com.chengyi.dto.TagStatusRequest;
import com.chengyi.dto.TagVO;
import com.chengyi.entity.OperationConfig;
import com.chengyi.entity.OperationPlacement;
import com.chengyi.security.RequireAdmin;
import com.chengyi.security.UserContext;
import com.chengyi.service.AdminOperationsService;
import com.chengyi.service.ArchiveService;
import com.chengyi.service.ArchiveTagService;
import com.chengyi.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@RequireAdmin
@Tag(name = "后台内容与运营")
@Validated
@RestController
@RequestMapping("/admin")
public class AdminContentController {

    private final ArchiveService archiveService;
    private final ArchiveTagService tagService;
    private final PostService postService;
    private final AdminOperationsService operationsService;

    public AdminContentController(ArchiveService archiveService, ArchiveTagService tagService,
                                  PostService postService, AdminOperationsService operationsService) {
        this.archiveService = archiveService;
        this.tagService = tagService;
        this.postService = postService;
        this.operationsService = operationsService;
    }

    @GetMapping("/content/archives")
    public Result<PageResult<ArchiveVO>> archives(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(archiveService.adminPage(status, page, size));
    }

    @Operation(summary = "审核档案")
    @PutMapping("/content/archives/{id}/audit")
    public Result<ArchiveVO> auditArchive(@PathVariable @Positive Long id,
                                          @Valid @RequestBody ContentAuditRequest request) {
        return Result.ok(archiveService.audit(id, UserContext.require().id(),
                request.approved(), request.remark()));
    }

    @GetMapping("/content/posts")
    public Result<PageResult<PostVO>> posts(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(postService.adminPage(status, page, size));
    }

    @Operation(summary = "审核动态")
    @PutMapping("/content/posts/{id}/audit")
    public Result<PostVO> auditPost(@PathVariable @Positive Long id,
                                    @Valid @RequestBody ContentAuditRequest request) {
        return Result.ok(postService.audit(id, UserContext.require().id(),
                request.approved(), request.remark()));
    }

    @Operation(summary = "公开或隐藏已审核动态")
    @PutMapping("/content/posts/{id}/visibility")
    public Result<PostVO> postVisibility(@PathVariable @Positive Long id,
                                         @Valid @RequestBody PostVisibilityRequest request) {
        return Result.ok(postService.updateVisibility(id, request.status()));
    }

    @GetMapping("/content/tags")
    public Result<PageResult<TagVO>> tags(@RequestParam(required = false) String keyword,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "10") int size) {
        return Result.ok(tagService.adminPage(keyword, page, size));
    }

    @Operation(summary = "创建档案标签")
    @PostMapping("/content/tags")
    public Result<TagVO> createTag(@Valid @RequestBody TagRequest request) {
        return Result.ok(tagService.create(request));
    }

    @Operation(summary = "编辑档案标签；重命名会同步历史 CSV 中的精确标签项")
    @PutMapping("/content/tags/{id}")
    public Result<TagVO> updateTag(@PathVariable @Positive Long id,
                                   @Valid @RequestBody TagRequest request) {
        return Result.ok(tagService.update(id, request));
    }

    @Operation(summary = "启停档案标签，历史 CSV 保持不变")
    @PutMapping("/content/tags/{id}/status")
    public Result<TagVO> tagStatus(@PathVariable @Positive Long id,
                                   @Valid @RequestBody TagStatusRequest request) {
        return Result.ok(tagService.updateStatus(id, request.enabled()));
    }

    @Operation(summary = "删除未被档案引用的标签")
    @DeleteMapping("/content/tags/{id}")
    public Result<Void> deleteTag(@PathVariable @Positive Long id) {
        tagService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "独立运营看板，含课程、AI 与持久化访问统计")
    @GetMapping("/operations/stats")
    public Result<OperationsStatsVO> stats() {
        return Result.ok(operationsService.stats());
    }

    @GetMapping("/operations/placements")
    public Result<List<OperationPlacement>> placements(@RequestParam(required = false) String position) {
        return Result.ok(operationsService.adminPlacements(position));
    }

    @PostMapping("/operations/placements")
    public Result<OperationPlacement> createPlacement(@Valid @RequestBody PlacementRequest request) {
        return Result.ok(operationsService.createPlacement(request));
    }

    @PutMapping("/operations/placements/{id}")
    public Result<OperationPlacement> updatePlacement(@PathVariable @Positive Long id,
                                                       @Valid @RequestBody PlacementRequest request) {
        return Result.ok(operationsService.updatePlacement(id, request));
    }

    @DeleteMapping("/operations/placements/{id}")
    public Result<Void> deletePlacement(@PathVariable @Positive Long id) {
        operationsService.deletePlacement(id);
        return Result.ok();
    }

    @GetMapping("/operations/configs")
    public Result<List<OperationConfig>> configs() {
        return Result.ok(operationsService.adminConfigs());
    }

    @PostMapping("/operations/configs")
    public Result<OperationConfig> createConfig(@Valid @RequestBody OperationConfigRequest request) {
        return Result.ok(operationsService.createConfig(request));
    }

    @PutMapping("/operations/configs/{id}")
    public Result<OperationConfig> updateConfig(@PathVariable @Positive Long id,
                                                 @Valid @RequestBody OperationConfigRequest request) {
        return Result.ok(operationsService.updateConfig(id, request));
    }

    @DeleteMapping("/operations/configs/{id}")
    public Result<Void> deleteConfig(@PathVariable @Positive Long id) {
        operationsService.deleteConfig(id);
        return Result.ok();
    }
}
