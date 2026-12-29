package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.CuratedCollectionItemsRequest;
import com.chengyi.dto.CuratedCollectionRequest;
import com.chengyi.dto.CuratedCollectionVO;
import com.chengyi.dto.PageResult;
import com.chengyi.security.UserContext;
import com.chengyi.service.CurationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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

@Tag(name = "我的专题策展")
@Validated
@RestController
@RequestMapping("/curations")
public class CurationController {
    private final CurationService curationService;

    public CurationController(CurationService curationService) {
        this.curationService = curationService;
    }

    @Operation(summary = "创建自己的策展，可同时提供初始作品")
    @PostMapping
    public Result<CuratedCollectionVO> create(@Valid @RequestBody CuratedCollectionRequest request) {
        return Result.ok(curationService.create(UserContext.require(), request));
    }

    @Operation(summary = "我的策展分页")
    @GetMapping("/mine")
    public Result<PageResult<CuratedCollectionVO>> mine(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return Result.ok(curationService.mine(UserContext.require(), page, size));
    }

    @Operation(summary = "本人或管理员预览策展")
    @GetMapping("/{id}")
    public Result<CuratedCollectionVO> detail(@PathVariable @Positive Long id) {
        return Result.ok(curationService.detail(id, UserContext.require()));
    }

    @Operation(summary = "编辑策展元数据，可选全量替换作品")
    @PutMapping("/{id}")
    public Result<CuratedCollectionVO> update(@PathVariable @Positive Long id,
                                               @Valid @RequestBody CuratedCollectionRequest request) {
        return Result.ok(curationService.update(id, UserContext.require(), request));
    }

    @Operation(summary = "按请求顺序全量替换策展作品")
    @PutMapping("/{id}/items")
    public Result<CuratedCollectionVO> replaceItems(
            @PathVariable @Positive Long id,
            @Valid @RequestBody CuratedCollectionItemsRequest request) {
        return Result.ok(curationService.replaceItems(id, UserContext.require(), request));
    }

    @Operation(summary = "发布策展")
    @PutMapping("/{id}/publish")
    public Result<CuratedCollectionVO> publish(@PathVariable @Positive Long id) {
        return Result.ok(curationService.publish(id, UserContext.require()));
    }

    @Operation(summary = "取消发布策展")
    @PutMapping("/{id}/unpublish")
    public Result<CuratedCollectionVO> unpublish(@PathVariable @Positive Long id) {
        return Result.ok(curationService.unpublish(id, UserContext.require()));
    }

    @Operation(summary = "删除策展及其条目，仅本人或管理员")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        curationService.delete(id, UserContext.require());
        return Result.ok();
    }
}
